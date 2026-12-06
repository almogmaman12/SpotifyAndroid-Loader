package app.spicetify.extension.spotify.addons;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONObject;

/** Keys are explicitly pinned per repository, never learned from downloaded content. */
public final class PublisherTrust {
    private final SharedPreferences prefs;
    private static final Object LOCK = new Object();
    public PublisherTrust(Context context) {
        prefs=context.getApplicationContext().getSharedPreferences("spotify_android_publisher_keys",Context.MODE_PRIVATE);
    }
    static String repo(String value) {
        if (!value.matches("[A-Za-z0-9-]{1,100}/[A-Za-z0-9_.-]{1,100}") ||
                value.endsWith("/.") || value.endsWith("/..")) throw new IllegalArgumentException("Enter owner/repository");
        return value.toLowerCase(Locale.ROOT);
    }
    static RSAPublicKey key(String encoded) throws Exception {
        if (encoded.length()>2048) throw new IllegalArgumentException("Public key too large");
        RSAPublicKey key=(RSAPublicKey) KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(Base64.decode(encoded,Base64.DEFAULT)));
        if(key.getModulus().bitLength()<2048 || key.getModulus().bitLength()>4096)
            throw new IllegalArgumentException("Use a 2048–4096 bit RSA key");
        return key;
    }
    public static String fingerprint(String encoded) throws Exception {
        byte[] bytes=MessageDigest.getInstance("SHA-256").digest(key(encoded).getEncoded());
        StringBuilder result=new StringBuilder();
        for(byte b:bytes) result.append(String.format(Locale.ROOT,"%02x",b&255));
        return result.toString();
    }
    public Map<String,String> keys() {
        synchronized(LOCK){
            Map<String,String> result=new TreeMap<>();
            for(Map.Entry<String,?> entry:prefs.getAll().entrySet())
                if(entry.getValue() instanceof String) result.put(entry.getKey(),(String)entry.getValue());
            return result;
        }
    }
    public void pin(String repository,String encoded) throws Exception {
        String normalized=repo(repository);
        String canonical=Base64.encodeToString(key(encoded).getEncoded(),Base64.NO_WRAP);
        synchronized(LOCK){
            if(!prefs.contains(normalized) && prefs.getAll().size()>=16) throw new IllegalArgumentException("Maximum 16 publisher keys");
            if(prefs.contains(normalized) && !canonical.equals(prefs.getString(normalized,null)))
                throw new IllegalArgumentException("Remove the old key before pinning a replacement");
            if(!prefs.edit().putString(normalized,canonical).commit()) throw new IllegalStateException("Could not save key");
        }
    }
    public void remove(String repository) {
        synchronized(LOCK){ if(!prefs.edit().remove(repo(repository)).commit()) throw new IllegalStateException("Could not remove key"); }
    }
    public String pinnedKey(String source) { synchronized(LOCK){return prefs.getString(AddonSource.publisher(source),null);} }

    static byte[] payload(String source,String raw) {
        return ("SpotifyAndroid-package-v1\n"+AddonSource.publisher(source)+"\n"+AddonSource.path(source)+"\n"+raw)
                .getBytes(StandardCharsets.UTF_8);
    }
    static void verify(String source,String raw,String sidecar,String encoded) throws Exception {
        JSONObject obj=new JSONObject(sidecar);
        if(obj.length()!=2 || !"rsa-sha256".equals(obj.getString("algorithm"))) throw new SecurityException("Unsupported signature format");
        String sig=obj.getString("signature");
        if(sig.length()>1024) throw new SecurityException("Signature too large");
        Signature verifier=Signature.getInstance("SHA256withRSA");
        verifier.initVerify(key(encoded));
        verifier.update(payload(source,raw));
        if(!verifier.verify(Base64.decode(sig,Base64.DEFAULT))) throw new SecurityException("Publisher signature is invalid");
    }
    /** Null means unpinned publisher, explicitly reviewed as unsigned. Pinned publishers fail closed. */
    public String check(String source,String raw) throws Exception {
        String encoded=pinnedKey(source);
        if(encoded==null) return null;
        verify(source,raw,AddonSource.download(AddonSource.atSameCommit(source,AddonSource.path(source)+".sig.json")),encoded);
        return encoded;
    }
    /** A verified download and trust check must stay bound through the store commit. */
    public void installReviewed(AddonStore store,AddonStore.Entry expected,AddonPackage addon,String source,String reviewedKey) throws Exception{
        synchronized(LOCK){
            requireUnchanged(source,reviewedKey);
            store.installVerified(expected,addon,source,reviewedKey==null?"":fingerprint(reviewedKey));
        }
    }

    boolean installAutomatic(AddonStore store,AddonStore.Entry expected,AddonPackage addon,String source,String verifiedKey) throws Exception{
        synchronized(LOCK){
            if(verifiedKey==null)return false;
            requireUnchanged(source,verifiedKey);
            String signer=fingerprint(verifiedKey);
            if(!AddonStore.eligible(expected,addon,source,signer))return false;
            store.installAutomatic(expected,addon,source,signer);
            return true;
        }
    }

    public void requireUnchanged(String source,String reviewedKey) {
        if(!java.util.Objects.equals(reviewedKey,pinnedKey(source))) throw new SecurityException("Publisher trust changed; review again");
    }
}
