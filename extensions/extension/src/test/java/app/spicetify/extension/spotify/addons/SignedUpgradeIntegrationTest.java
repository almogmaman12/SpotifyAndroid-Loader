package app.spicetify.extension.spotify.addons;
import android.content.Context;
import android.util.Base64;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class SignedUpgradeIntegrationTest {
    private static final String SOURCE="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
    private String raw(int version)throws Exception{
        return new JSONObject("{\"api\":5,\"runtime\":\"javascript-v5\",\"id\":\"signed-test\",\"name\":\"Test\",\"permissions\":[\"player.read\"],\"script\":\"void 0;\"}").put("version",version).toString();
    }
    private String sign(KeyPair pair,String raw)throws Exception{
        Signature sig=Signature.getInstance("SHA256withRSA");sig.initSign(pair.getPrivate());sig.update(PublisherTrust.payload(SOURCE,raw));
        return new JSONObject().put("algorithm","rsa-sha256").put("signature",Base64.encodeToString(sig.sign(),Base64.NO_WRAP)).toString();
    }
    @Test public void verifiedUpdateAndRollback()throws Exception{
        Context context=RuntimeEnvironment.getApplication();
        context.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE).edit().clear().commit();
        context.getSharedPreferences("spotify_android_publisher_keys",Context.MODE_PRIVATE).edit().clear().commit();
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);KeyPair pair=generator.generateKeyPair();
        String pub=Base64.encodeToString(pair.getPublic().getEncoded(),Base64.NO_WRAP);
        PublisherTrust trust=new PublisherTrust(context);trust.pin("owner/repo",pub);
        AddonStore store=new AddonStore(context);
        String one=raw(1),two=raw(2);
        PublisherTrust.verify(SOURCE,one,sign(pair,one),pub);
        trust.installReviewed(store,null,AddonPackage.parse(one),SOURCE,pub);
        store.setEnabled("signed-test",true);store.setAutoUpdate(store.list().get(0),true);
        AddonStore.Entry old=store.list().get(0);
        String sidecar=sign(pair,two);
        assertThrows(SecurityException.class,()->PublisherTrust.verify(SOURCE,raw(3),sidecar,pub));
        PublisherTrust.verify(SOURCE,two,sidecar,pub);
        assertTrue(trust.installAutomatic(store,old,AddonPackage.parse(two),SOURCE,pub));
        AddonStore.Entry updated=store.list().get(0);assertEquals(2,updated.addon.version);assertTrue(updated.enabled);
        store.failIfCurrent(updated,"test");assertEquals(1,store.list().get(0).addon.version);assertFalse(store.list().get(0).autoUpdate);
    }
}
