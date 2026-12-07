package app.spicetify.extension.spotify.extensions;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class PlaylistEditTest{
    private final String playlist="spotify:playlist:"+"p".repeat(22),track="spotify:track:"+"t".repeat(22),binding="fixture-revision";
    private byte[] response(String signature,boolean owner,boolean canRemove,String... ids){
        return namedResponse(signature,owner,canRemove,null,ids);
    }
    private byte[] namedResponse(String signature,boolean owner,boolean canRemove,String title,String... ids){
        Wire.Writer outer=new Wire.Writer(),status=new Wire.Writer(),data=new Wire.Writer(),p=new Wire.Writer(),meta=new Wire.Writer(),allows=new Wire.Writer(),caps=new Wire.Writer();
        status.varint(1,200);outer.message(1,status);
        meta.string(1,playlist);if(title!=null)meta.string(2,title);meta.bool(4,owner);meta.bool(17,true);allows.bool(1,true);allows.bool(2,canRemove);meta.message(18,allows);
        p.message(1,meta);data.message(2,p);caps.bool(5,true);data.message(24,caps);data.varint(4,1000);data.string(29,signature);
        for(String id:ids){Wire.Writer row=new Wire.Writer();row.string(7,id);row.string(18,track);data.message(1,row);}
        outer.message(2,data);return outer.toByteArray();
    }
    @Test public void nativeConfirmationTitleRequiresSameOwnedPlaylistAndReviewedRow()throws Exception{
        byte[] raw=namedResponse("signature",true,true,"QA playlist","row-a");
        JSONObject page=PlaylistEdit.reviewPage(raw,playlist,700,1,binding);
        String token=page.getJSONArray("items").getJSONObject(0).getString("editToken");
        PlaylistEdit.Command edit=PlaylistEdit.parse("playlistRemove:700:"+track+":"+token);
        assertEquals("QA playlist",PlaylistEdit.verifiedName(raw,playlist,binding,edit));
        assertFalse(page.toString().contains("QA playlist"));
        assertNull(PlaylistEdit.verifiedName(raw,"spotify:playlist:"+"q".repeat(22),binding,edit));
        assertNull(PlaylistEdit.verifiedName(raw,playlist,"other-revision",edit));
        assertNull(PlaylistEdit.verifiedName(namedResponse("signature",false,true,"QA playlist","row-a"),playlist,binding,edit));
        assertNull(PlaylistEdit.verifiedName(namedResponse("signature",true,true,"QA playlist","row-b"),playlist,binding,edit));
        assertNull(PlaylistEdit.verifiedName(namedResponse("signature",true,true,"fake\nprompt","row-a"),playlist,binding,edit));
        assertNull(PlaylistEdit.verifiedName(response("signature",true,true,"row-a"),playlist,binding,edit));
    }
    @Test public void duplicateTrackOccurrencesReceiveDifferentReviewTokens()throws Exception{
        JSONObject p=PlaylistEdit.reviewPage(response("signature",true,true,"row-a","row-b"),playlist,700,2,binding);
        JSONArray rows=p.getJSONArray("items");String a=rows.getJSONObject(0).getString("editToken"),b=rows.getJSONObject(1).getString("editToken");
        assertNotEquals(a,b);assertFalse(p.toString().contains("row-a"));assertFalse(p.toString().contains("signature"));
        byte[] raw=PlaylistEdit.build(response("signature",true,true,"row-b"),playlist,binding,"playlistRemove:701:"+track+":"+b);
        assertNotNull(raw);Wire.Reader r=new Wire.Reader(raw);assertTrue(r.next());assertEquals(1,r.field());assertEquals(playlist,r.string());
        assertTrue(r.next());Wire.Reader op=r.message();assertTrue(op.next());assertEquals(1,op.field());assertEquals("remove",op.string());
        assertTrue(op.next());assertEquals(8,op.field());assertEquals("row-b",op.string());assertFalse(op.next());assertFalse(r.next());
        byte[] move=PlaylistEdit.build(response("signature",true,true,"row-b"),playlist,binding,"playlistMoveEnd:701:"+track+":"+b);
        assertNotNull(move);r=new Wire.Reader(move);r.next();r.skip();r.next();op=r.message();op.next();assertEquals("move",op.string());op.next();assertEquals(3,op.field());assertEquals("end",op.string());op.next();assertEquals(8,op.field());assertEquals("row-b",op.string());assertFalse(op.next());
    }
    @Test public void missingOwnershipPermissionsOrChangedIdentityCannotEdit()throws Exception{
        String token=PlaylistEdit.reviewPage(response("signature",true,true,"row-a"),playlist,700,1,binding).getJSONArray("items").getJSONObject(0).getString("editToken");
        String command="playlistRemove:700:"+track+":"+token;
        assertNull(PlaylistEdit.build(response("new signature",true,true,"row-a"),playlist,binding,command));
        assertNull(PlaylistEdit.build(response("signature",true,true,"row-b"),playlist,binding,command));
        assertNull(PlaylistEdit.build(response("signature",true,false,"row-a"),playlist,binding,command));
        assertNull(PlaylistEdit.build(response("signature",false,true,"row-a"),playlist,binding,command));
        assertNull(PlaylistEdit.build(response("signature",true,true,"row-a"),playlist,"other-revision",command));
        assertNull(PlaylistEdit.build(response("signature",true,true,"row-a"),playlist,binding,command.replace(":700:",":701:")));
        JSONObject duplicate=PlaylistEdit.reviewPage(response("signature",true,true,"row-a","row-a"),playlist,700,2,binding);
        assertFalse(duplicate.getJSONArray("items").getJSONObject(0).has("editToken"));
        assertNull(PlaylistEdit.parse("playlistRemove:100001:"+track+":"+token));
        assertEquals("playlist.edit",NativeWriteRequest.scope(command));
        assertThrows(IllegalArgumentException.class,()->NativeWriteRequest.build(command));
    }
    @Test public void moveBeforeRequiresTwoMatchingFreshOccurrences()throws Exception{
        byte[] source=response("signature",true,true,"row-a"),target=response("signature",true,true,"row-b");
        String a=PlaylistEdit.reviewPage(source,playlist,700,1,binding).getJSONArray("items").getJSONObject(0).getString("editToken");
        String b=PlaylistEdit.reviewPage(target,playlist,900,1,binding).getJSONArray("items").getJSONObject(0).getString("editToken");
        String command="playlistMoveBefore:700:"+track+":"+a+":900:"+track+":"+b;
        assertEquals("playlist.edit",NativeWriteRequest.scope(command));
        assertNull(PlaylistEdit.build(source,playlist,binding,command));
        byte[] result=PlaylistEdit.buildBefore(source,target,playlist,binding,command);assertNotNull(result);
        Wire.Reader outer=new Wire.Reader(result);assertTrue(outer.next());assertEquals(playlist,outer.string());assertTrue(outer.next());
        Wire.Reader op=outer.message();assertTrue(op.next());assertEquals(1,op.field());assertEquals("move",op.string());
        assertTrue(op.next());assertEquals(2,op.field());assertEquals("row-b",op.string());
        assertTrue(op.next());assertEquals(8,op.field());assertEquals("row-a",op.string());assertFalse(op.next());
        assertNull(PlaylistEdit.buildBefore(source,response("changed",true,true,"row-b"),playlist,binding,command));
        assertNull(PlaylistEdit.buildBefore(source,response("signature",true,true,"other"),playlist,binding,command));
        assertNull(PlaylistEdit.buildBefore(source,response("signature",false,true,"row-b"),playlist,binding,command));
        String same=PlaylistEdit.reviewPage(source,playlist,900,1,binding).getJSONArray("items").getJSONObject(0).getString("editToken");
        assertNull(PlaylistEdit.buildBefore(source,source,playlist,binding,"playlistMoveBefore:700:"+track+":"+a+":900:"+track+":"+same));
        assertNull(PlaylistEdit.parse(command.replace(":900:",":700:")));
    }
}
