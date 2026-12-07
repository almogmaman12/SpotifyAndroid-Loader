package app.spicetify.extension.spotify.addons;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.json.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class NetworkResourceTest {
    @Test public void exactUrlsAndPublicAddressesOnly()throws Exception{
        assertEquals("example.org",NetworkResource.create("fetch","https://example.org/data.json").host);
        for(String u:new String[]{"http://example.org/data","https://example.org:443/data","https://example.org/a?b=c","https://example.org/a#b","https://user@example.org/data","https://127.0.0.1/data","https://foo.local/data","https://example.org/a/../b","https://example.org/a%2fb","https://example.org//a"})assertThrows(JSONException.class,()->NetworkResource.create("fetch",u));
        for(String ip:new String[]{"0.1.2.3","10.1.2.3","127.0.0.1","100.64.1.1","169.254.169.254","172.16.0.1","192.168.0.1","192.0.2.1","198.18.0.1","198.51.100.1","203.0.113.1","224.0.0.1","::1","2606:4700::1111"})assertFalse(ip,PublicResourceFetch.publicAddress(InetAddress.getByName(ip)));
        assertTrue(PublicResourceFetch.publicAddress(InetAddress.getByName("1.1.1.1")));
    }
    private String parse(String s)throws IOException{return PublicResourceFetch.parse(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));}
    @Test public void onlyBoundedSuccessfulJsonResponses()throws Exception{
        assertEquals("{}",parse("HTTP/1.0 200 OK\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n{}"));
        for(String s:new String[]{"HTTP/1.1 302 Found\r\nLocation: https://example.org/x\r\n\r\n","HTTP/1.0 200 OK\r\nContent-Type: text/html\r\n\r\n{}","HTTP/1.0 200 OK\r\nContent-Type: application/json\r\nContent-Length: 8193\r\n\r\n","HTTP/1.0 200 OK\r\nContent-Type: application/json\r\nContent-Length: 3\r\n\r\n{}","HTTP/1.0 200 OK\r\nContent-Type: application/json\r\nTransfer-Encoding: chunked\r\n\r\n","HTTP/1.0 200 OK\r\nContent-Type: application/json\r\n\r\n"+"x".repeat(8193)})assertThrows(IOException.class,()->parse(s));
    }
    @Test public void resourceRequiresDeclaredActionAndReadOnlyScopes()throws Exception{
        JSONObject p=new JSONObject().put("id","network-test").put("name","Network test").put("version",1).put("api",17).put("runtime","javascript-v17").put("script","void 0;")
            .put("permissions",new JSONArray().put("player.read").put("ui.pages").put("network.get"))
            .put("pages",new JSONArray().put(new JSONObject().put("title","Test").put("rows",new JSONArray().put(new JSONObject().put("type","action").put("key","fetch").put("label","Fetch")))))
            .put("resources",new JSONArray().put(new JSONObject().put("action","fetch").put("url","https://example.org/data.json")));
        AddonPackage addon=AddonPackage.parse(p.toString());assertNotNull(NetworkResource.forAction(addon,"fetch"));assertNull(NetworkResource.forAction(addon,"other"));
        p.getJSONArray("permissions").put("player.skip");assertThrows(JSONException.class,()->AddonPackage.parse(p.toString()));
        p.getJSONArray("permissions").remove(3);p.getJSONArray("resources").getJSONObject(0).put("action","other");assertThrows(JSONException.class,()->AddonPackage.parse(p.toString()));
    }
}
