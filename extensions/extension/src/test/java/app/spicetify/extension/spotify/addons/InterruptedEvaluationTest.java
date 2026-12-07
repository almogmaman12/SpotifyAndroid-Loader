package app.spicetify.extension.spotify.addons;
import android.content.Context;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE)
public class InterruptedEvaluationTest {
    private AddonStore s;
    private android.content.SharedPreferences prefs;
    private static final String SOURCE="https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json";
    @Before public void setup()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        prefs=c.getSharedPreferences("spotify_android_addons_v1",Context.MODE_PRIVATE);prefs.edit().clear().commit();
        s=new AddonStore(c);
        s.install(AddonPackage.parse("{\"api\":1,\"runtime\":\"rules-v1\",\"id\":\"test\",\"name\":\"Test\",\"version\":1,\"permissions\":[\"player.read\",\"notifications.show\"],\"rule\":{\"event\":\"trackChanged\",\"action\":\"toast\",\"message\":\"Hello\"}}"),SOURCE);
        s.setEnabled("test",true);
    }
    @Test public void repeatedInterruptedEvaluationsEnterSafeMode()throws Exception{
        assertTrue(s.beginEvaluation(s.list().get(0)));
        s.recoverPreviousProcess("new-process",1000000);
        assertFalse(s.list().get(0).enabled);assertFalse(s.safeMode());
        s.setEnabled("test",true);assertTrue(s.beginEvaluation(s.list().get(0)));
        s.recoverPreviousProcess("another-process",1001000);
        assertTrue(s.safeMode());assertFalse(s.list().get(0).enabled);
        s.setSafeMode(false);assertFalse(s.safeMode());
    }
    @Test public void completedAndStaleEvaluationDoNotDisableNewRevision()throws Exception{
        AddonStore.Entry entry=s.list().get(0);
        assertTrue(s.beginEvaluation(entry));s.finishEvaluation(entry);
        s.recoverPreviousProcess("new-process",1000000);assertTrue(s.isCurrent(entry));
        assertTrue(s.beginEvaluation(entry));s.setEnabled("test",true);
        s.recoverPreviousProcess("new-process",1000000);assertTrue(s.list().get(0).enabled);
    }
}
