package app.spicetify.extension.spotify.settings;

import android.app.Activity;
import android.app.Dialog;
import android.app.AlertDialog;
import android.os.Looper;
import org.robolectric.Shadows;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import app.spicetify.extension.spotify.addons.AddonPackage;
import app.spicetify.extension.spotify.addons.AddonStore;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE,shadows=AddonWorkspaceTest.WithExtensions.class)
public class AddonWorkspaceTest {
    @Implements(value=InstalledPatches.class,isInAndroidSdk=false)
    public static class WithExtensions {
        @Implementation public static boolean extensions(){return true;}
    }
    @Test public void oneControlScreenContainsBothPagesAndKeepsThemAfterSaving()throws Exception{
        try(var controller=Robolectric.buildActivity(Activity.class).setup()){
            Activity activity=controller.get();
            AddonStore store=new AddonStore(activity);
            String json="{\"api\":7,\"runtime\":\"javascript-v7\",\"id\":\"workspace-test\",\"name\":\"Workspace fixture\",\"version\":1,\"permissions\":[\"player.read\",\"storage.local\",\"ui.pages\"],\"settings\":[{\"key\":\"slot\",\"label\":\"Choose slot\",\"type\":\"number\",\"min\":0,\"max\":10,\"default\":0}],\"pages\":[{\"title\":\"Review\",\"rows\":[{\"type\":\"setting\",\"key\":\"slot\"},{\"type\":\"action\",\"label\":\"Review row\",\"key\":\"review\"}]},{\"title\":\"Apply\",\"rows\":[{\"type\":\"setting\",\"key\":\"slot\"},{\"type\":\"action\",\"label\":\"Apply review\",\"key\":\"apply\"}]}],\"script\":\"Spotify.Events.on('pageAction',t=>{});\"}";
            store.install(AddonPackage.parse(json),"https://raw.githubusercontent.com/owner/repo/0123456789012345678901234567890123456789/addon.json");
            SpicetifySettingsScreen.open(activity,SpicetifySettingsScreen.PAGE_ADDONS);
            Dialog manager=ShadowDialog.getLatestDialog();
            View root=manager.getWindow().getDecorView();
            View open=text(root,"Open controls");assertNotNull(open);open.performClick();
            assertNotNull(text(root,"Review row"));assertNotNull(text(root,"Apply review"));
            assertEquals(1,countText(root,"Choose slot"));
            View row=description(root,"Choose slot. 0");assertNotNull(row);row.performClick();
            AlertDialog edit=(AlertDialog)ShadowDialog.getLatestDialog();
            EditText input=findEdit(edit.getWindow().getDecorView());assertNotNull(input);input.setText("3");
            edit.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            // AlertController delivers the click to a main-thread Handler.
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertNotNull(text(root,"Review row"));assertNotNull(text(root,"Apply review"));
            assertNotNull(description(root,"Choose slot. 3"));
            assertEquals(3,store.settings(store.list().get(0)).getInt("slot"));
            assertEquals(1,countText(root,"Choose slot"));

            View management=description(root,"Manage add-on. Permissions, manual updates and recovery");
            assertNotNull(management);
            View permissions=description(root,"Manage permissions. Review or revoke required capabilities");
            assertNotNull(permissions);
            assertFalse(permissions.isShown());
            management.performClick();
            assertTrue(permissions.isShown());
            permissions.performClick();
            View back=description(root,"Back to controls. Return to this add-on");
            assertNotNull(back);back.performClick();
            assertNotNull(description(root,"Choose slot. 3"));
            description(root,"Manage add-on. Permissions, manual updates and recovery").performClick();
            description(root,"Manage permissions. Review or revoke required capabilities").performClick();
            manager.onBackPressed();
            assertNotNull(description(root,"Choose slot. 3"));
            manager.onBackPressed();
            assertTrue(manager.isShowing());
            assertNotNull(text(root,"Your add-ons"));
            assertNull(text(root,"Review row"));
            description(root,"Active pages. Open pinned pages and quick controls").performClick();
            assertNotNull(text(root,"Add-on dashboard"));
            assertNotNull(text(root,"No active pages"));
            manager.onBackPressed();
            assertNotNull(text(root,"Your add-ons"));
        }
    }
    @Test public void browseAndSettingsAreDirectDestinationsAndUpdatesStayManual(){
        try(var controller=Robolectric.buildActivity(Activity.class).setup()){
            Activity activity=controller.get();
            SpicetifySettingsScreen.open(activity,SpicetifySettingsScreen.PAGE_ADDONS);
            View root=ShadowDialog.getLatestDialog().getWindow().getDecorView();
            assertNotNull(text(root,"Installed"));
            View browse=text(root,"Browse");
            assertNotNull(browse);browse.performClick();
            assertNotNull(text(root,"Marketplace"));
            assertNotNull(text(root,"Manual updates"));
            assertNotNull(text(root,"Install from GitHub"));
            View settings=text(root,"Settings");
            assertNotNull(settings);settings.performClick();
            assertNotNull(text(root,"Loader settings"));
            assertNotNull(description(root,"Safe mode. Pause execution without deleting add-ons."));
            assertNotNull(text(root,"Developer tools"));
            assertNull(text(root,"Manual updates"));
        }
    }
    private static View text(View v,String value){
        if(v instanceof TextView&&value.contentEquals(((TextView)v).getText()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View x=text(g.getChildAt(i),value);if(x!=null)return x;}}
        return null;
    }
    private static int countText(View v,String value){
        int n=v instanceof TextView&&value.contentEquals(((TextView)v).getText())?1:0;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)n+=countText(g.getChildAt(i),value);}
        return n;
    }
    private static View description(View v,String value){
        if(v.getContentDescription()!=null&&value.contentEquals(v.getContentDescription()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View x=description(g.getChildAt(i),value);if(x!=null)return x;}}
        return null;
    }
    private static EditText findEdit(View v){
        if(v instanceof EditText)return (EditText)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){EditText x=findEdit(g.getChildAt(i));if(x!=null)return x;}}
        return null;
    }
}
