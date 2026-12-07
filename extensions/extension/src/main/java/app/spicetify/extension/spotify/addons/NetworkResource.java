package app.spicetify.extension.spotify.addons;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.*;

/** Exact, immutable public HTTPS resource bound to one declared page action. */
public final class NetworkResource {
    public final String action,url,host,path;
    private NetworkResource(String action,String url,String host,String path){this.action=action;this.url=url;this.host=host;this.path=path;}
    private static final java.util.regex.Pattern URL=java.util.regex.Pattern.compile("https://([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*\\.[a-z]{2,63})(/[A-Za-z0-9_./~-]{1,200})");
    static NetworkResource create(String action,String url)throws JSONException{
        if(action==null||!action.matches("[A-Za-z0-9_.-]{1,48}")||url==null||url.length()>300)throw new JSONException("Invalid HTTPS resource");
        java.util.regex.Matcher m=URL.matcher(url);
        if(!m.matches())throw new JSONException("Use an exact lowercase HTTPS DNS host and static path");
        String host=m.group(1),path=m.group(2);
        if(host.length()>253||host.endsWith(".local")||host.endsWith(".localhost")||host.endsWith(".internal")||host.endsWith(".home")||host.endsWith(".lan")||host.endsWith(".onion")||path.contains("//")||java.util.Arrays.asList(path.split("/")).contains("..")||java.util.Arrays.asList(path.split("/")).contains("."))throw new JSONException("Unsupported resource address");
        return new NetworkResource(action,url,host,path);
    }
    static List<NetworkResource> parse(JSONArray rows,List<AddonPage> pages)throws JSONException{
        if(rows.length()<1||rows.length()>3)throw new JSONException("One to three HTTPS resources required");
        Set<String> keys=new HashSet<>(),seen=new HashSet<>();
        for(AddonPage page:pages)for(AddonPage.Row row:page.rows)if("action".equals(row.type))keys.add(row.key);
        List<NetworkResource> result=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            if(row.length()!=2||!(row.get("action") instanceof String)||!(row.get("url") instanceof String))throw new JSONException("Invalid resource");
            NetworkResource resource=create(row.getString("action"),row.getString("url"));
            if(!keys.contains(resource.action)||!seen.add(resource.action))throw new JSONException("Resource needs a unique declared page action");
            result.add(resource);
        }
        return result;
    }
    public static NetworkResource forAction(AddonPackage addon,String key){
        for(NetworkResource r:addon.resources)if(r.action.equals(key))return r;
        return null;
    }
}
