package app.spicetify.extension.spotify.addons;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import java.io.IOException;

/** Only immutable catalog assets, explicit user request, verified bytes, bounded bitmap allocation. */
public final class CatalogImages {
    private static final int MAX_BYTES=512*1024,MAX_PIXELS=1600000;
    private static final LruCache<String,Bitmap> CACHE=new LruCache<String,Bitmap>(8*1024*1024){
        @Override protected int sizeOf(String key,Bitmap bitmap){return bitmap.getAllocationByteCount();}
    };
    private CatalogImages(){}
    public static Bitmap load(AddonCatalog.Media media)throws IOException{
        String key=media.url+"#"+media.hash;
        Bitmap cached=CACHE.get(key);if(cached!=null)return cached;
        byte[] bytes=AddonSource.fetchBytes(media.url,"image/png,image/jpeg",MAX_BYTES);
        if(!media.hash.equals(AddonSource.fingerprint(bytes)))throw new IOException("Image hash mismatch");
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
        if(!"image/png".equals(bounds.outMimeType)&&!"image/jpeg".equals(bounds.outMimeType))throw new IOException("Unsupported image format");
        if(bounds.outWidth<1||bounds.outHeight<1||bounds.outWidth>2048||bounds.outHeight>2048||(long)bounds.outWidth*bounds.outHeight>MAX_PIXELS)throw new IOException("Image dimensions exceed limit");
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(bitmap==null)throw new IOException("Image decode failed");
        CACHE.put(key,bitmap);return bitmap;
    }
}
