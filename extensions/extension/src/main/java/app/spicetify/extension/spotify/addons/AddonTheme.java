package app.spicetify.extension.spotify.addons;
import java.util.*;
import org.json.*;
import app.spicetify.extension.spotify.theme.ThemeResolver;
import app.spicetify.extension.spotify.theme.ThemeState;

/** Static palettes, never a script-controlled theme mutation. */
public final class AddonTheme {
    public final String name;
    public final int background,surface,accent;
    private AddonTheme(String name,int bg,int surface,int accent){
        this.name=name;this.background=bg;this.surface=surface;this.accent=accent;
    }
    private static int color(JSONObject row,String key)throws JSONException{
        Object v=row.get(key);
        if(!(v instanceof String)||!((String)v).matches("#[a-fA-F0-9]{6}"))throw new JSONException("Expected opaque RGB: "+key);
        return 0xff000000|Integer.parseInt(((String)v).substring(1),16);
    }
    private static double linear(int v){double s=v/255.0;return s<=0.04045?s/12.92:Math.pow((s+0.055)/1.055,2.4);}
    private static double lum(int c){return 0.2126*linear(c>>16&255)+0.7152*linear(c>>8&255)+0.0722*linear(c&255);}
    private static double contrast(int a,int b){double x=lum(a),y=lum(b);return (Math.max(x,y)+0.05)/(Math.min(x,y)+0.05);}
    static List<AddonTheme> parse(JSONArray list)throws JSONException{
        if(list.length()<1||list.length()>3)throw new JSONException("Provide one to three palettes");
        List<AddonTheme> result=new ArrayList<>();Set<String> names=new HashSet<>();
        for(int i=0;i<list.length();i++){
            JSONObject row=list.getJSONObject(i);Object title=row.get("name");
            if(row.length()!=4||!(title instanceof String))throw new JSONException("Invalid palette fields");
            String name=(String)title;
            if(name.trim().isEmpty()||name.length()>48||name.matches("(?s).*\\p{C}.*")||!names.add(name))throw new JSONException("Invalid palette name");
            int bg=color(row,"background"),surface=color(row,"surface"),accent=color(row,"accent");
            for(int c:new int[]{bg,surface})if(contrast(c,0xffffffff)<4.5||contrast(c,0xffb3b3b3)<3||contrast(c,accent)<3)
                throw new JSONException("Palette needs dark readable surfaces and contrasting accent");
            result.add(new AddonTheme(name,bg,surface,accent));
        }
        return Collections.unmodifiableList(result);
    }
    public ThemeState.Selection selection(String addonName){
        Map<String,Integer> roles=new LinkedHashMap<>();
        roles.put("main",background);roles.put("card",surface);roles.put("button",accent);
        return new ThemeState.Selection(ThemeState.SCHEME,addonName+" · "+name,ThemeResolver.resolve(roles,"button").colors);
    }
}
