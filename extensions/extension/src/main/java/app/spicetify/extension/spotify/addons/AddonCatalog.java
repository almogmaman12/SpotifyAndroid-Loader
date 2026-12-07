package app.spicetify.extension.spotify.addons;

import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Catalog entries are data only. Packages are resolved at the catalog's exact commit. */
public final class AddonCatalog {
    public static final String OFFICIAL = "https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/1c5741d62d6fc58d41416c35359cd04d222f5ed5/catalog-v3.json";
    public final String name;
    public final List<Item> items;
    public static final class Item {
        public final String id, name, description, url, hash, category, developer, changelog;
        public final int version;
        public final Compatibility compatibility;
        public final List<Media> media;
        public final List<Release> history;
        Item(String id, String name, String description, String url, String hash, int version, String category, String developer, String changelog,Compatibility compatibility,List<Media> media,List<Release> history) {
            this.id=id; this.name=name; this.description=description; this.url=url; this.hash=hash; this.version=version; this.category=category; this.developer=developer; this.changelog=changelog;this.compatibility=compatibility;this.media=Collections.unmodifiableList(media);this.history=Collections.unmodifiableList(history);
        }
        public AddonPackage verify(String raw) throws JSONException {
            if (!hash.equals(AddonSource.fingerprint(raw))) throw new JSONException("Catalog package hash mismatch");
            AddonPackage addon = AddonPackage.parse(raw);
            if (!id.equals(addon.id) || version != addon.version || !name.equals(addon.name))
                throw new JSONException("Catalog package metadata mismatch");
            if(compatibility!=null && addon.api!=compatibility.api)throw new JSONException("Catalog API mismatch");
            return addon;
        }
    }
    public static final class Compatibility {
        public final int api,minAndroid;
        public final List<String> spotifyVersions;
        Compatibility(int api,int minAndroid,List<String> versions){this.api=api;this.minAndroid=minAndroid;this.spotifyVersions=Collections.unmodifiableList(versions);}
        public String problem(int sdk,String spotifyVersion){
            if(api>AddonPackage.MAX_API)return "Requires newer loader API "+api;
            if(sdk<minAndroid)return "Requires Android SDK "+minAndroid;
            if(!spotifyVersions.isEmpty()&&!spotifyVersions.contains(spotifyVersion))return "Spotify version not listed by developer";
            return null;
        }
    }
    public static final class Media {
        public final String kind,url,hash,alt;
        Media(String kind,String url,String hash,String alt){this.kind=kind;this.url=url;this.hash=hash;this.alt=alt;}
    }
    public static final class Release {
        public final int version;
        public final String url,hash,changelog;
        Release(int version,String url,String hash,String changelog){this.version=version;this.url=url;this.hash=hash;this.changelog=changelog;}
        public AddonPackage verify(String raw,String id)throws JSONException{
            if(!hash.equals(AddonSource.fingerprint(raw)))throw new JSONException("Historical package hash mismatch");
            AddonPackage p=AddonPackage.parse(raw);
            if(!id.equals(p.id)||version!=p.version)throw new JSONException("Historical package metadata mismatch");
            return p;
        }
    }
    private static int positive(JSONObject obj,String key,int max)throws JSONException{
        Object n=obj.get(key);if(!(n instanceof Integer)||(Integer)n<1||(Integer)n>max)throw new JSONException("Invalid "+key);return (Integer)n;
    }
    private static String hash(JSONObject obj)throws JSONException{
        String h=field(obj,"sha256",64);if(!h.matches("[a-f0-9]{64}"))throw new JSONException("Invalid hash");return h;
    }
    private static Compatibility compatibility(JSONObject c)throws JSONException{
        if(c.length()!=3)throw new JSONException("Invalid compatibility");
        int api=positive(c,"api",1000),min=positive(c,"minAndroid",1000);
        if(min<24)throw new JSONException("Invalid Android minimum");
        JSONArray a=c.getJSONArray("spotifyVersions");if(a.length()>8)throw new JSONException("Too many Spotify versions");
        List<String> versions=new ArrayList<>();
        for(int i=0;i<a.length();i++){Object v=a.get(i);if(!(v instanceof String)||!((String)v).matches("[0-9]+(?:\\.[0-9]+){1,4}")||((String)v).length()>40||versions.contains(v))throw new JSONException("Invalid Spotify version");versions.add((String)v);}
        return new Compatibility(api,min,versions);
    }
    private static List<Media> media(JSONArray a,String source)throws JSONException{
        if(a.length()>4)throw new JSONException("Too many images");
        List<Media> out=new ArrayList<>();Set<String> urls=new HashSet<>();boolean icon=false;
        for(int i=0;i<a.length();i++){
            JSONObject row=a.getJSONObject(i);String kind=field(row,"kind",12),url=AddonSource.assetAtSameCommit(source,field(row,"path",256));
            if(row.length()!=4||(!"icon".equals(kind)&&!"screenshot".equals(kind))||!urls.add(url)||("icon".equals(kind)&&icon))throw new JSONException("Invalid media");
            if("icon".equals(kind))icon=true;
            out.add(new Media(kind,url,hash(row),field(row,"alt",120)));
        }
        return out;
    }
    private static List<Release> history(JSONArray a,String source,int version)throws JSONException{
        if(a.length()>10)throw new JSONException("Too many historical releases");
        List<Release> out=new ArrayList<>();Set<Integer> seen=new HashSet<>();
        for(int i=0;i<a.length();i++){
            JSONObject row=a.getJSONObject(i);int v=positive(row,"version",Integer.MAX_VALUE);
            if(row.length()!=4||v>=version||!seen.add(v))throw new JSONException("Invalid historical version");
            out.add(new Release(v,AddonSource.atCommit(source,field(row,"commit",40)),hash(row),field(row,"changelog",400)));
        }
        out.sort((x,y)->Integer.compare(y.version,x.version));return out;
    }
    private AddonCatalog(String name, List<Item> items) {
        this.name=name; this.items=Collections.unmodifiableList(items);
    }
    public static AddonCatalog parse(String pinned, String raw) throws JSONException {
        AddonSource.publisher(pinned);
        if (raw.length() > AddonPackage.MAX_BYTES) throw new JSONException("Catalog too large");
        JSONObject catalog=StrictJson.object(raw,AddonPackage.MAX_BYTES);
        Object schema=catalog.get("schema");
        boolean v3=Integer.valueOf(3).equals(schema);
        boolean v2=v3||Integer.valueOf(2).equals(schema);
        if ((!Integer.valueOf(1).equals(schema) && !v2) || catalog.length()!=3) throw new JSONException("Unsupported catalog");
        String name=field(catalog,"name",80);
        JSONArray rows=catalog.getJSONArray("addons");
        if(rows.length()>40) throw new JSONException("Catalog exceeds 40 entries");
        Set<String> ids=new HashSet<>();
        List<Item> items=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            String id=field(row,"id",64), title=field(row,"name",80), desc=field(row,"description",240);
            String hash=field(row,"sha256",64), path=field(row,"path",256);
            Object version=row.get("version");
            if(row.length()!=(v3?12:v2?9:6) || !id.matches("[a-z0-9][a-z0-9._-]{0,63}") || !ids.add(id) ||
                    !hash.matches("[a-f0-9]{64}") || !(version instanceof Integer) || (Integer)version<1)
                throw new JSONException("Invalid catalog item");
            String url=AddonSource.atSameCommit(pinned,path);
            items.add(new Item(id,title,desc,url,hash,(Integer)version,
                    v2?field(row,"category",40):"Other",v2?field(row,"developer",80):AddonSource.publisher(url),v2?field(row,"changelog",400):"No changelog supplied.",
                    v3?compatibility(row.getJSONObject("compatibility")):null,
                    v3?media(row.getJSONArray("media"),pinned):new ArrayList<>(),
                    v3?history(row.getJSONArray("history"),url,(Integer)version):new ArrayList<>()));
        }
        return new AddonCatalog(name,items);
    }
    private static String field(JSONObject obj,String key,int max) throws JSONException {
        Object v=obj.get(key);
        if (!(v instanceof String) || ((String)v).trim().isEmpty() || ((String)v).length()>max ||
                ((String)v).matches("(?s).*\\p{C}.*")) throw new JSONException("Invalid "+key);
        return (String)v;
    }
}
