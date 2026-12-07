package app.spicetify.extension.spotify.extensions;

import java.io.IOException;
import org.json.*;

/** Fresh bounded range results; preserves wire rows and never invents an absolute playing position. */
final class NativeListPage {
    private static final int MAX_BYTES=1024*1024;
    private NativeListPage(){}
    static JSONObject parse(byte[] raw,String source,String uri,int offset,int limit)throws IOException,JSONException{
        if(raw==null||raw.length>MAX_BYTES||offset<0||offset>100000||limit<1||limit>64)return null;
        boolean library="library".equals(source);
        if(!library&&!"playlist".equals(source)&&!"likedSongs".equals(source))return null;
        Wire.Reader r=new Wire.Reader(raw);
        Long status=null,total=null,remaining=null;
        byte[] data=null,header=null;
        JSONArray rows=new JSONArray();
        boolean loading=false,loadingSeen=false;
        while(r.next()){
            int field=r.field();
            if(library){
                if(field==98){if(status!=null)return null;status=number(r);}
                else if(field==1){if(header!=null)return null;header=bytes(r);}
                else if(field==2){if(rows.length()>=limit)return null;rows.put(libraryRow(bytes(r)));}
                else if(field==3)return null; // Separate pinned rows would make offset semantics ambiguous.
                else r.skip();
            }else{
                if(field==1){
                    if(status!=null)return null;
                    status=scalar(bytes(r),1);
                }else if(field==2){if(data!=null)return null;data=bytes(r);}
                else r.skip();
            }
        }
        if(status==null||status!=200)return null;
        if(library){
            if(header==null)return null;
            total=scalar(header,17);remaining=scalar(header,9);
            Long value=scalar(header,12);loading=value!=null&&value!=0;
        }else{
            if(data==null)return null;
            Wire.Reader p=new Wire.Reader(data);
            while(p.next())switch(p.field()){
                case 1:
                    if(rows.length()>=limit)return null;
                    String track=text(bytes(p),18);
                    rows.put(track!=null&&track.matches("spotify:track:[A-Za-z0-9]{22}")?item(track,"track",null):JSONObject.NULL);break;
                case 4:if(total!=null)return null;total=number(p);break;
                case 6:if(loadingSeen)return null;loadingSeen=true;loading=number(p)!=0;break;
                default:p.skip();
            }
        }
        if(loading||total!=null&&(total<0||total>Integer.MAX_VALUE)||remaining!=null&&(remaining<0||remaining>Integer.MAX_VALUE))return null;
        long end=(long)offset+rows.length();
        if(total!=null&&(rows.length()>0&&end>total||rows.length()<limit&&end<total))return null;
        if(library&&total!=null&&remaining!=null&&remaining!=Math.max(0,total-end))return null;
        // Omitted protobuf zero and absent counters cannot prove an empty or complete collection.
        Long next=null;
        if(rows.length()>0&&end<=100000&&(total!=null&&end<total||total==null&&remaining!=null&&remaining>0))next=end;
        return new JSONObject().put("source",source).put("uri",uri==null?JSONObject.NULL:uri).put("offset",offset).put("limit",limit)
            .put("total",total==null?JSONObject.NULL:total).put("nextOffset",next==null?JSONObject.NULL:next).put("items",rows);
    }
    private static byte[] bytes(Wire.Reader r)throws IOException{if(r.type()!=2)throw new IOException("Invalid page field");return r.bytes();}
    private static long number(Wire.Reader r)throws IOException{if(r.type()!=0)throw new IOException("Invalid page scalar");return r.varint();}
    private static Long scalar(byte[] raw,int field)throws IOException{
        Wire.Reader r=new Wire.Reader(raw);Long value=null;
        while(r.next()){if(r.field()!=field){r.skip();continue;}if(value!=null)throw new IOException("Duplicate page scalar");value=number(r);}return value;
    }
    private static String text(byte[] raw,int field)throws IOException{
        Wire.Reader r=new Wire.Reader(raw);String value=null;
        while(r.next()){if(r.field()!=field){r.skip();continue;}if(value!=null)throw new IOException("Duplicate page text");value=new String(bytes(r),java.nio.charset.StandardCharsets.UTF_8);}return value;
    }
    private static JSONObject item(String uri,String kind,String name)throws JSONException{
        return new JSONObject().put("uri",uri).put("kind",kind).put("name",name==null?JSONObject.NULL:name);
    }
    private static Object libraryRow(byte[] raw)throws IOException,JSONException{
        Wire.Reader r=new Wire.Reader(raw);byte[] info=null;String kind=null;boolean unsupported=false;
        while(r.next()){
            int f=r.field();
            if(f==1){if(info!=null)throw new IOException("Duplicate entity info");info=bytes(r);}
            else if(f>=2&&f<=6){if(kind!=null||unsupported)throw new IOException("Ambiguous entity kind");kind=f==2?"album":f==3?"artist":f==4?"playlist":null;unsupported=kind==null;r.skip();}
            else r.skip();
        }
        if(info==null||kind==null||unsupported)return JSONObject.NULL;
        String uri=text(info,3),name=text(info,2);
        if(uri==null||!uri.matches("spotify:"+kind+":[A-Za-z0-9]{22}")||Esperanto.isLikedSongs(uri))return JSONObject.NULL;
        if(name!=null){name=name.replaceAll("\\p{C}","");if(name.length()>120)name=name.substring(0,120);}
        return item(uri,kind,name);
    }
}
