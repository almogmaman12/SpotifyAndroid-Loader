package app.spicetify.extension.spotify.addons;

import android.util.Base64;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class PublisherTrustTest {
    private static final String SOURCE="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
    @Test public void signatureBindsBytesRepositoryAndPath() throws Exception {
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);
        KeyPair pair=generator.generateKeyPair();
        String pub=Base64.encodeToString(pair.getPublic().getEncoded(),Base64.NO_WRAP);
        Signature signer=Signature.getInstance("SHA256withRSA");signer.initSign(pair.getPrivate());
        signer.update(PublisherTrust.payload(SOURCE,"original"));
        String sidecar=new JSONObject().put("algorithm","rsa-sha256").put("signature",Base64.encodeToString(signer.sign(),Base64.NO_WRAP)).toString();
        PublisherTrust.verify(SOURCE,"original",sidecar,pub);
        assertThrows(SecurityException.class,()->PublisherTrust.verify(SOURCE,"changed",sidecar,pub));
        assertThrows(SecurityException.class,()->PublisherTrust.verify(SOURCE.replace("owner/repo","owner/other"),"original",sidecar,pub));
        assertThrows(SecurityException.class,()->PublisherTrust.verify(SOURCE.replace("addon.json","other.json"),"original",sidecar,pub));
        assertEquals(64,PublisherTrust.fingerprint(pub).length());
    }
}
