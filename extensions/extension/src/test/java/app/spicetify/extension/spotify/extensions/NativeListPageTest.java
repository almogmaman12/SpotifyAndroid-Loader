package app.spicetify.extension.spotify.extensions;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class NativeListPageTest{
    private final String track="spotify:track:"+"a".repeat(22),playlist="spotify:playlist:"+"b".repeat(22);
    private byte[] playlist(int status,int total,boolean loading){
        Wire.Writer outer=new Wire.Writer(),s=new Wire.Writer(),data=new Wire.Writer(),row=new Wire.Writer();
        s.varint(1,status);outer.message(1,s);
        row.string(18,track);data.message(1,row);data.message(1,new Wire.Writer());data.message(1,row);
        data.varint(4,total);data.bool(6,loading);outer.message(2,data);return outer.toByteArray();
    }
    @Test public void pageBeyondScanPreservesDuplicatesAndMissingRows()throws Exception{
        JSONObject p=NativeListPage.parse(playlist(200,1000,false),"playlist",playlist,700,3);
        assertNotNull(p);assertEquals(700,p.getInt("offset"));assertEquals(703,p.getInt("nextOffset"));
        JSONArray items=p.getJSONArray("items");assertEquals(3,items.length());assertEquals(track,items.getJSONObject(0).getString("uri"));
        assertTrue(items.isNull(1));assertEquals(track,items.getJSONObject(2).getString("uri"));
        assertNull(NativeListPage.parse(playlist(403,1000,false),"playlist",playlist,700,3));
        assertNull(NativeListPage.parse(playlist(200,1000,true),"playlist",playlist,700,3));
        assertNull(NativeListPage.parse(playlist(200,1000,false),"playlist",playlist,700,2));
        assertNull(NativeListPage.parse(playlist(200,1000,false),"playlist",playlist,700,4));
    }
    @Test public void libraryRowsAreNotDeduplicatedOrShifted()throws Exception{
        Wire.Writer outer=new Wire.Writer(),header=new Wire.Writer(),entity=new Wire.Writer(),info=new Wire.Writer();
        header.varint(17,10);header.varint(9,4);outer.message(1,header);info.string(3,playlist);info.string(2,"Example");entity.message(1,info);entity.message(4,new Wire.Writer());
        outer.message(2,entity);outer.message(2,new Wire.Writer());outer.message(2,entity);outer.varint(98,200);
        JSONObject page=NativeListPage.parse(outer.toByteArray(),"library",null,3,3);
        assertNotNull(page);assertEquals(6,page.getInt("nextOffset"));assertTrue(page.isNull("uri"));assertTrue(page.getJSONArray("items").isNull(1));
        assertEquals("playlist",page.getJSONArray("items").getJSONObject(2).getString("kind"));
        outer.message(3,entity);assertNull(NativeListPage.parse(outer.toByteArray(),"library",null,3,3));
    }
}
