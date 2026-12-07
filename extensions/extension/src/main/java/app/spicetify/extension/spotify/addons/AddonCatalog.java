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
    public static final String OFFICIAL = "https://raw.githubusercontent.com/almogmaman12/SpotifyAndroid-Loader/c0a9f40a60b96033003645537c88ae9854bcaaa9/catalog-v2.json";
    public final String name;
    public final List<Item> items;
    public static final class Item {
        public final String id, name, description, url, hash, category, developer, changelog;
        public final int version;
        Item(String id, String name, String description, String url, String hash, int version, String category, String developer, String changelog) {
            this.id=id; this.name=name; this.description=description; this.url=url; this.hash=hash; this.version=version; this.category=category; this.developer=developer; this.changelog=changelog;
        }
        public AddonPackage verify(String raw) throws JSONException {
            if (!hash.equals(AddonSource.fingerprint(raw))) throw new JSONException("Catalog package hash mismatch");
            AddonPackage addon = AddonPackage.parse(raw);
            if (!id.equals(addon.id) || version != addon.version || !name.equals(addon.name))
                throw new JSONException("Catalog package metadata mismatch");
            return addon;
        }
    }
    private AddonCatalog(String name, List<Item> items) {
        this.name=name; this.items=Collections.unmodifiableList(items);
    }
    public static AddonCatalog parse(String pinned, String raw) throws JSONException {
        AddonSource.publisher(pinned);
        if (raw.length() > AddonPackage.MAX_BYTES) throw new JSONException("Catalog too large");
        JSONObject catalog=new JSONObject(raw);
        Object schema=catalog.get("schema");
        boolean v2=Integer.valueOf(2).equals(schema);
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
            if(row.length()!=(v2?9:6) || !id.matches("[a-z0-9][a-z0-9._-]{0,63}") || !ids.add(id) ||
                    !hash.matches("[a-f0-9]{64}") || !(version instanceof Integer) || (Integer)version<1)
                throw new JSONException("Invalid catalog item");
            String url=AddonSource.atSameCommit(pinned,path);
            items.add(new Item(id,title,desc,url,hash,(Integer)version,
                    v2?field(row,"category",40):"Other",v2?field(row,"developer",80):AddonSource.publisher(url),v2?field(row,"changelog",400):"No changelog supplied."));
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
