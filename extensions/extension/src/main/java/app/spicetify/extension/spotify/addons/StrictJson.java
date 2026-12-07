package app.spicetify.extension.spotify.addons;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import org.json.JSONException;
import org.json.JSONObject;

/** All loader interchange schemas use integer numbers. Reject ambiguous or lenient JSON syntax. */
final class StrictJson {
    private final String raw;
    private int pos,tokens;
    private StrictJson(String raw){this.raw=raw;}
    static JSONObject object(String raw,int max)throws JSONException{
        if(raw==null||raw.length()>max||raw.getBytes(StandardCharsets.UTF_8).length>max)throw new JSONException("JSON size limit");
        StrictJson parser=new StrictJson(raw);
        parser.space();if(parser.peek()!='{')throw invalid();
        parser.value(0);parser.space();if(parser.pos!=raw.length())throw invalid();
        return new JSONObject(raw);
    }
    private static JSONException invalid(){return new JSONException("Invalid or ambiguous loader JSON");}
    private char peek(){return pos<raw.length()?raw.charAt(pos):'\0';}
    private void space(){while(pos<raw.length()){char c=peek();if(c!=' '&&c!='\n'&&c!='\r'&&c!='\t')break;pos++;}}
    private boolean take(char c){space();if(pos<raw.length()&&peek()==c){pos++;return true;}return false;}
    private void expect(char c)throws JSONException{if(!take(c))throw invalid();}
    private void value(int depth)throws JSONException{
        if(depth>32||++tokens>100000)throw invalid();
        space();
        switch(peek()){
            case '{':
                pos++;HashSet<String> names=new HashSet<>();
                if(take('}'))return;
                do{space();String name=string();if(!names.add(name))throw invalid();expect(':');value(depth+1);}while(take(','));
                expect('}');return;
            case '[':
                pos++;if(take(']'))return;
                do{value(depth+1);}while(take(','));
                expect(']');return;
            case '"':string();return;
            case 't':literal("true");return;
            case 'f':literal("false");return;
            case 'n':literal("null");return;
            default:number();
        }
    }
    private void literal(String text)throws JSONException{
        if(!raw.startsWith(text,pos))throw invalid();pos+=text.length();
    }
    private static boolean digit(char c){return c>='0'&&c<='9';}
    private void number()throws JSONException{
        if(peek()=='-')pos++;
        if(peek()=='0'){pos++;if(digit(peek()))throw invalid();}
        else{if(peek()<'1'||peek()>'9')throw invalid();while(digit(peek()))pos++;}
        if(peek()=='.'||peek()=='e'||peek()=='E')throw invalid();
    }
    private String string()throws JSONException{
        if(peek()!='"')throw invalid();pos++;
        StringBuilder out=new StringBuilder();
        while(pos<raw.length()){
            char c=raw.charAt(pos++);
            if(c=='"'){
                for(int i=0;i<out.length();i++){
                    char unit=out.charAt(i);
                    if(Character.isHighSurrogate(unit)){if(++i>=out.length()||!Character.isLowSurrogate(out.charAt(i)))throw invalid();}
                    else if(Character.isLowSurrogate(unit))throw invalid();
                }
                return out.toString();
            }
            if(c<32)throw invalid();
            if(c!='\\'){out.append(c);continue;}
            if(pos>=raw.length())throw invalid();
            switch(raw.charAt(pos++)){
                case '"':out.append('"');break;
                case '\\':out.append('\\');break;
                case '/':out.append('/');break;
                case 'b':out.append('\b');break;
                case 'f':out.append('\f');break;
                case 'n':out.append('\n');break;
                case 'r':out.append('\r');break;
                case 't':out.append('\t');break;
                case 'u':
                    if(pos+4>raw.length())throw invalid();
                    int n=0;
                    for(int j=0;j<4;j++){
                        char h=raw.charAt(pos++);int v=h>='0'&&h<='9'?h-'0':h>='a'&&h<='f'?h-'a'+10:h>='A'&&h<='F'?h-'A'+10:-1;
                        if(v<0)throw invalid();n=n*16+v;
                    }
                    out.append((char)n);break;
                default:throw invalid();
            }
        }
        throw invalid();
    }
}
