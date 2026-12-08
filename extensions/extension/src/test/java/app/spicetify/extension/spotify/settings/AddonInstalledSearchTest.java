package app.spicetify.extension.spotify.settings;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import app.spicetify.extension.spotify.addons.AddonPackage;
import app.spicetify.extension.spotify.addons.AddonStore;
import org.json.JSONObject;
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
@Config(sdk=35,manifest=Config.NONE,shadows=AddonInstalledSearchTest.WithExtensions.class)
public class AddonInstalledSearchTest {
    @Implements(value=InstalledPatches.class,isInAndroidSdk=false)
    public static class WithExtensions {
        @Implementation public static boolean extensions(){return true;}
    }

    @Test public void matchesLocalNamesIdsAndRepositoriesAndRestoresQueryOnBack()throws Exception{
        try(var controller=Robolectric.buildActivity(Activity.class).setup()){
            Activity activity=controller.get();
            AddonStore store=new AddonStore(activity);
            install(store,"coffee-times","Caf\u00e9 Timer","owner-a/timing");
            install(store,"desk-notes","Desk Notes","owner-b/notes");
            SpicetifySettingsScreen.open(activity,SpicetifySettingsScreen.PAGE_ADDONS);
            Dialog dialog=ShadowDialog.getLatestDialog();
            View root=dialog.getWindow().getDecorView();
            EditText query=search(root);
            assertNotNull(query);
            assertFalse(query.hasFocus());
            assertNotNull(visibleText(root,"Showing 2 of 2"));

            query.setText(" CAFE timing ");
            assertNotNull(visibleText(root,"Showing 1 of 2"));
            assertNotNull(visibleText(root,"Caf\u00e9 Timer"));
            assertNull(visibleText(root,"Desk Notes"));

            View controls=visibleText(root,"Manage add-on");
            assertNotNull(controls);
            controls.performClick();
            assertNotNull(visibleText(root,"Version 1"));
            dialog.onBackPressed();
            query=search(root);
            assertNotNull(query);
            assertEquals(" CAFE timing ",query.getText().toString());
            assertNotNull(visibleText(root,"Showing 1 of 2"));

            query.setText("desk-notes owner-b/notes");
            assertNull(visibleText(root,"Caf\u00e9 Timer"));
            assertNotNull(visibleText(root,"Desk Notes"));
            query.setText("not-installed");
            assertNotNull(visibleText(root,"Showing 0 of 2"));
            assertNotNull(visibleText(root,"No matching add-ons"));
            View clear=find(root,v->"Clear installed search".contentEquals(v.getContentDescription()==null?"":v.getContentDescription()));
            assertNotNull(clear);
            clear.performClick();
            assertEquals("",query.getText().toString());
            assertNull(visibleText(root,"No matching add-ons"));
            assertNotNull(visibleText(root,"Showing 2 of 2"));
            assertEquals(2,store.list().size());
            assertTrue(store.list().stream().noneMatch(e->e.enabled));
        }
    }

    private static void install(AddonStore store,String id,String name,String repo)throws Exception{
        String json=new JSONObject().put("api",2).put("id",id).put("name",name).put("version",1)
            .put("runtime","javascript-v2").put("permissions",new org.json.JSONArray().put("player.read"))
            .put("script","Spotify.Events.on('trackChanged',()=>{});").toString();
        store.install(AddonPackage.parse(json),"https://raw.githubusercontent.com/"+repo
            +"/0123456789012345678901234567890123456789/addon.json");
    }

    private static EditText search(View root){
        return (EditText)find(root,v->v instanceof EditText
            && "Search installed add-ons".contentEquals(((EditText)v).getHint()));
    }

    private static View visibleText(View root,String text){
        return find(root,v->v.isShown()&&v instanceof TextView&&text.contentEquals(((TextView)v).getText()));
    }

    private static View find(View root,java.util.function.Predicate<View> condition){
        if(condition.test(root))return root;
        if(root instanceof ViewGroup){
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++){
                View next=find(group.getChildAt(i),condition);
                if(next!=null)return next;
            }
        }
        return null;
    }
}
