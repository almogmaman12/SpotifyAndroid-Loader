package app.spicetify.extension.spotify.settings;

import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.Button;
import android.view.View;
import app.spicetify.extension.spotify.addons.AddonCatalog;
import app.spicetify.extension.spotify.addons.CatalogPreferences;
import app.spicetify.extension.spotify.addons.AddonPackage;
import app.spicetify.extension.spotify.addons.AddonSource;
import app.spicetify.extension.spotify.addons.AddonStore;
import app.spicetify.extension.spotify.addons.AddonSetting;
import app.spicetify.extension.spotify.addons.AddonPage;
import app.spicetify.extension.spotify.addons.PublisherTrust;
import app.spicetify.extension.spotify.addons.UpdateCenter;
import app.spicetify.extension.spotify.extensions.AddonRuntime;

final class AddonSettings {
    private AddonSettings() {}

    static void build(SpicetifySettingsScreen screen, LinearLayout content) {
        AddonStore store=new AddonStore(screen);
        store.retireDevelopmentFixtures();
        page(screen,content,store,"Installed");
        java.util.List<AddonStore.Entry> entries=store.list();
        int active=0;for(AddonStore.Entry e:entries)if(e.enabled && !store.safeMode())active++;
        LinearLayout overview=AddonUi.card(content);
        AddonUi.infoRow(overview,"Your add-ons","Manage your Spotify experience · Loader 0.8");
        LinearLayout stats=AddonUi.line(screen);
        AddonUi.chip(stats,entries.size()+" installed",false);
        AddonUi.chip(stats,active+" active",active>0);
        overview.addView(stats);
        AddonUi.primary(overview,"Explore marketplace",v->marketplace(screen,content,store));
        AddonUi.actionRow(overview,"Install from GitHub","Review a commit-pinned package",v->install(screen,content,store));
        if(store.safeMode())AddonUi.infoRow(overview,"Safe mode is on","All add-on execution is paused.");
        AddonUi.label(content,"Installed");
        if(entries.isEmpty())AddonUi.empty(content,"Start with a clean library","Your installed add-ons will appear here. Browse the marketplace or install a package from GitHub.");
        for(AddonStore.Entry entry:entries){
            String id=entry.addon.id;
            LinearLayout card=AddonUi.card(content);
            AddonUi.toggleRow(card, entry.addon.name, "v" + entry.addon.version + " · " + AddonSource.publisher(entry.source) + (entry.error.isEmpty() ? "" : "\n"+entry.error),
                    entry.enabled, (button, on) -> {
                        if (!on) change(screen, content, () -> store.setEnabled(id, false));
                        else new AlertDialog.Builder(screen).setTitle("Enable " + entry.addon.name)
                                .setMessage("Grant these permissions? " + permissions(entry.addon) + (entry.addon.permissions.contains("player.play") ? "\nThis add-on can start another playlist or album." : "") + (entry.addon.permissions.contains("player.skip") ? "\nThis add-on can skip the currently playing song." : "") + "\n" + (entry.addon.script != null ? "Runs JavaScript in the Android sandbox, if supported." : "No JavaScript."))
                                .setPositiveButton("Enable", (d, w) -> change(screen, content, () -> store.setEnabledReviewed(entry)))
                                .setNegativeButton("Cancel", (d,w) -> build(screen, content))
                                .setOnCancelListener(d -> build(screen, content)).show();
                    });
            LinearLayout chips=AddonUi.line(screen);
            AddonUi.chip(chips,store.safeMode()?"Paused":entry.enabled?"Enabled":"Disabled",entry.enabled&&!store.safeMode());
            if(!entry.signer.isEmpty())AddonUi.chip(chips,"Signed",true);
            card.addView(chips);
            AddonUi.actionRow(card,"Manage add-on","Settings, permissions, updates and diagnostics",v->manage(screen,content,store,entry));
        }
        AddonUi.label(content,"Loader controls");
        LinearLayout controls=AddonUi.card(content);
        AddonUi.toggleRow(controls,"Safe mode","Pause execution without deleting add-ons.",store.safeMode(),(button,on)->change(screen,content,()->store.setSafeMode(on)));
        AddonUi.actionRow(controls,"Refresh status","Reload the installed list",v->build(screen,content));
        AddonUi.actionRow(controls,"Developer tools","Source inspection and local logs",v->developer(screen,content,store));
        AddonUi.actionRow(controls,"Reload add-on runtime","Refresh active listeners",v->{AddonRuntime.reload(screen);Toast.makeText(screen,"Runtime reloaded",Toast.LENGTH_SHORT).show();});
    }

    private static void manage(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry){
        page(screen,content,store,entry.addon.name);
        String id=entry.addon.id;
        LinearLayout info=AddonUi.card(content);
        AddonUi.infoRow(info,"Version "+entry.addon.version,AddonSource.publisher(entry.source)+" · "+entry.addon.runtime);
        AddonUi.infoRow(info,"Permissions",permissions(entry.addon));
        AddonUi.infoRow(info,"Publisher trust",entry.signer.isEmpty()?"Unverified":"Signature verified at installation");
        if(!entry.error.isEmpty())AddonUi.infoRow(info,"Last error",entry.error);
        LinearLayout actions=AddonUi.card(content);
            for(AddonPage page:entry.addon.pages)AddonUi.actionRow(actions,entry.addon.name+" · "+page.title,"Open custom page",v->customPage(screen,content,store,entry,page));
            if (!entry.addon.settings.isEmpty()) AddonUi.actionRow(actions,"Settings","Configure this add-on",v->addonSettings(screen,content,store,entry));
            if (!entry.signer.isEmpty()) AddonUi.toggleRow(actions,"Automatic updates","Same signing key, runtime and no new permissions.",entry.autoUpdate,(button,on)->change(screen,content,()->store.setAutoUpdate(entry,on)));
            if (entry.addon.script != null) AddonUi.actionRow(actions, "Diagnostics",
                    entry.runs + " successful events" + (entry.lastRun == 0 ? "" : " · last " + new java.util.Date(entry.lastRun)), v ->
                            new AlertDialog.Builder(screen).setTitle("Diagnostics")
                                    .setMessage("Successful events: " + entry.runs + "\nLast log: " + entry.log +
                                            "\nLast error: " + entry.error).setPositiveButton("Close", null).show());
            if (entry.addon.permissions.contains("storage.local")) AddonUi.actionRow(actions, "Clear local data",
                    "Delete this add-on's local storage, including its rollback copy.", v ->
                            new AlertDialog.Builder(screen).setTitle("Clear local data?")
                                    .setPositiveButton("Clear", (d,w) -> change(screen, content, () -> store.clearStorage(id)))
                                    .setNegativeButton("Cancel", null).show());
            AddonUi.actionRow(actions, "Check for update",
                    "Look for a newer version at the same GitHub repository path.", v -> download(screen, content, store, entry.source, entry, null));
            if (entry.canRollback) AddonUi.actionRow(actions, "Restore previous version",
                    "Restore previous version, disabled.", v -> change(screen, content, () -> store.rollback(id)));
            AddonUi.actionRow(actions, "Remove add-on", AddonSource.publisher(entry.source),
                    v -> new AlertDialog.Builder(screen).setTitle("Remove " + entry.addon.name + "?")
                            .setPositiveButton("Remove", (d,w) -> change(screen, content, () -> store.remove(id)))
                            .setNegativeButton("Cancel", null).show());
    }

    private static void developer(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        page(screen,content,store,"Developer tools");
        AddonUi.infoRow(content,"Local diagnostics","No remote debugging service; source remains commit-pinned and changes require review.");
        if(store.list().isEmpty())AddonUi.empty(content,"No installed add-ons","Install an add-on to inspect its source and logs.");
        for(AddonStore.Entry entry:store.list()){
            LinearLayout card=AddonUi.card(content);
            AddonUi.infoRow(card,entry.addon.name,"Version "+entry.addon.version);
            AddonUi.actionRow(card,"Source: "+entry.addon.name,entry.source,v->new AlertDialog.Builder(screen)
                    .setTitle(entry.addon.name+" · v"+entry.addon.version)
                    .setMessage(entry.addon.script==null?entry.addon.json():entry.addon.script)
                    .setPositiveButton("Close",null).show());
            AddonUi.actionRow(card,"Logs: "+entry.addon.name,"Last 20 log entries",v->{
                try{new AlertDialog.Builder(screen).setTitle(entry.addon.name+" logs").setMessage(store.diagnosticHistory(entry))
                        .setPositiveButton("Close",null).show();}
                catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
            });
            AddonUi.actionRow(card,"Review latest: "+entry.addon.name,"Download and review a higher version without repatching.",v->download(screen,content,store,entry.source,entry,null));
        }
    }

    private static void customPage(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry,AddonPage model){
        page(screen,content,store,entry.addon.name+" · "+model.title);
        LinearLayout form=AddonUi.card(content);
        try{
            org.json.JSONObject data=store.settings(entry);
            for(AddonPage.Row row:model.rows){
                if(row.key.isEmpty()){AddonUi.infoRow(form,row.label,row.text);continue;}
                for(AddonSetting setting:entry.addon.settings)if(setting.key.equals(row.key)){
                    Object value=data.get(setting.key);
                    if("toggle".equals(setting.type))
                        AddonUi.toggleRow(form,setting.label,"",Boolean.TRUE.equals(value),(button,on)->saveSetting(screen,content,store,entry,setting.key,on));
                    else AddonUi.actionRow(form,setting.label,String.valueOf(value),v->editSetting(screen,content,store,entry,setting,value));
                }
            }
        }catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();build(screen,content);}
    }

    private static void addonSettings(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store, AddonStore.Entry entry) {
        page(screen,content,store,entry.addon.name+" settings");
        LinearLayout form=AddonUi.card(content);
        try{
            org.json.JSONObject data=store.settings(entry);
            String previousSection="";
            for(AddonSetting setting:entry.addon.settings){
                if(!setting.section.equals(previousSection) && !setting.section.isEmpty())
                    AddonUi.label(form,setting.section);
                previousSection=setting.section;
                Object value=data.get(setting.key);
                if("toggle".equals(setting.type))
                    AddonUi.toggleRow(form,setting.label,"",Boolean.TRUE.equals(value),(button,on)->
                            saveSetting(screen,content,store,entry,setting.key,on));
                else AddonUi.actionRow(form,setting.label,String.valueOf(value),v->
                            editSetting(screen,content,store,entry,setting,value));
            }
        }catch(Exception error){Toast.makeText(screen,error.getMessage(),Toast.LENGTH_LONG).show();build(screen,content);}
    }

    private static void editSetting(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry,AddonSetting setting,Object value){
        if("select".equals(setting.type)){
            new AlertDialog.Builder(screen).setTitle(setting.label)
                    .setSingleChoiceItems(setting.options.toArray(new String[0]),setting.options.indexOf(value),(d,w)->{
                        d.dismiss();saveSetting(screen,content,store,entry,setting.key,setting.options.get(w));
                    }).setNegativeButton("Cancel",null).show();
            return;
        }
        if("slider".equals(setting.type)){
            LinearLayout layout=SpotifyStyle.column(screen);
            android.widget.TextView label=new android.widget.TextView(screen);
            label.setText(String.valueOf(value));layout.addView(label);
            android.widget.SeekBar slider=new android.widget.SeekBar(screen);
            slider.setMax(setting.max-setting.min);
            slider.setProgress((Integer)value-setting.min);
            layout.addView(slider);
            slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(android.widget.SeekBar bar,int progress,boolean user){label.setText(String.valueOf(progress+setting.min));}
                public void onStartTrackingTouch(android.widget.SeekBar bar){}
                public void onStopTrackingTouch(android.widget.SeekBar bar){}
            });
            new AlertDialog.Builder(screen).setTitle(setting.label).setView(layout).setNegativeButton("Cancel",null)
                    .setPositiveButton("Save",(d,w)->saveSetting(screen,content,store,entry,setting.key,slider.getProgress()+setting.min)).show();
            return;
        }
        if("color".equals(setting.type)){
            LinearLayout layout=SpotifyStyle.column(screen);
            android.widget.TextView preview=new android.widget.TextView(screen);
            preview.setText("Color preview");preview.setGravity(android.view.Gravity.CENTER);
            layout.addView(preview,new LinearLayout.LayoutParams(-1,SpotifyStyle.dp(screen,56)));
            int initial=android.graphics.Color.parseColor((String)value);
            int[] channels={android.graphics.Color.red(initial),android.graphics.Color.green(initial),android.graphics.Color.blue(initial)};
            String[] names={"Red","Green","Blue"};
            Runnable refresh=()->{
                preview.setBackgroundColor(android.graphics.Color.rgb(channels[0],channels[1],channels[2]));
                preview.setTextColor(channels[0]*299+channels[1]*587+channels[2]*114>128000?android.graphics.Color.BLACK:android.graphics.Color.WHITE);
                preview.setText(String.format(java.util.Locale.ROOT,"#%02X%02X%02X",channels[0],channels[1],channels[2]));
            };
            for(int i=0;i<3;i++){
                final int channel=i;
                android.widget.TextView name=new android.widget.TextView(screen);name.setText(names[i]);layout.addView(name);
                android.widget.SeekBar bar=new android.widget.SeekBar(screen);bar.setMax(255);bar.setProgress(channels[i]);layout.addView(bar);
                bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
                    public void onProgressChanged(android.widget.SeekBar b,int progress,boolean user){channels[channel]=progress;refresh.run();}
                    public void onStartTrackingTouch(android.widget.SeekBar b){}
                    public void onStopTrackingTouch(android.widget.SeekBar b){}
                });
            }
            refresh.run();
            new AlertDialog.Builder(screen).setTitle(setting.label).setView(layout).setNegativeButton("Cancel",null)
                    .setPositiveButton("Save",(d,w)->saveSetting(screen,content,store,entry,setting.key,preview.getText().toString())).show();
            return;
        }
        EditText input=new EditText(screen);input.setSingleLine(true);SpotifyStyle.style(input);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(120)});
        if("number".equals(setting.type)){
            input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
            input.setHint(setting.min+" to "+setting.max);
        }
        input.setText(String.valueOf(value));
        new AlertDialog.Builder(screen).setTitle(setting.label).setView(input).setNegativeButton("Cancel",null)
                .setPositiveButton("Save",(d,w)->{
                    try{
                        Object next="number".equals(setting.type)?Integer.valueOf(input.getText().toString().trim()):input.getText().toString();
                        saveSetting(screen,content,store,entry,setting.key,next);
                    }catch(NumberFormatException e){Toast.makeText(screen,"Invalid number",Toast.LENGTH_SHORT).show();}
                }).show();
    }

    private static void saveSetting(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry,String key,Object value){
        try{
            store.setSetting(entry,key,value);
            AddonRuntime.reload(screen);
            for(AddonStore.Entry current:store.list())if(current.addon.id.equals(entry.addon.id)){
                addonSettings(screen,content,store,current);return;
            }
        }catch(Exception error){Toast.makeText(screen,error.getMessage(),Toast.LENGTH_LONG).show();}
        build(screen,content);
    }

    private static void navigation(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,String selected){
        android.widget.HorizontalScrollView scroll=new android.widget.HorizontalScrollView(screen);
        scroll.setHorizontalScrollBarEnabled(false);scroll.setFillViewport(true);
        LinearLayout row=AddonUi.line(screen);scroll.addView(row,new android.widget.HorizontalScrollView.LayoutParams(-2,-2));
        for(String tab:new String[]{"Installed","Marketplace","Updates","Sources"}){
            Button button=AddonUi.button(screen,tab,tab.equals(selected),v->{
                switch(tab){
                    case "Marketplace":marketplace(screen,content,store);break;
                    case "Updates":updates(screen,content,store);break;
                    case "Sources":sources(screen,content,store);break;
                    default:build(screen,content);
                }
            });
            button.setTextSize(13);button.setSelected(tab.equals(selected));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,SpotifyStyle.dp(screen,48));p.setMarginEnd(SpotifyStyle.dp(screen,6));row.addView(button,p);
        }
        content.addView(scroll,new LinearLayout.LayoutParams(-1,-2));AddonUi.space(content,16);
    }

    private static void page(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,String title){
        content.removeAllViews();
        String selected="Catalog sources".equals(title)||"Trusted publisher keys".equals(title)?"Sources":
                "Marketplace".equals(title)||"Browse add-ons".equals(title)?"Marketplace":"Updates".equals(title)?"Updates":"Installed";
        navigation(screen,content,store,selected);
        String description="Installed".equals(title)?"Your extensions, in one place":
                "Marketplace".equals(title)?"Discover packages from trusted sources":
                "Updates".equals(title)?"Keep your add-ons current, on your terms":
                "Catalog sources".equals(title)?"Manage repositories and publisher trust":"SpotifyAndroid Loader";
        AddonUi.heading(content,title,description);
    }

    private static void marketplace(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        page(screen,content,store,"Marketplace");
        for(String source:new CatalogPreferences(screen).sources()){
            LinearLayout card=AddonUi.card(content);
            boolean official=source.equals(AddonCatalog.OFFICIAL);
            AddonUi.infoRow(card,official?"Official marketplace":AddonSource.publisher(source),official?"Curated add-ons from the loader project":"Custom GitHub catalog");
            AddonUi.primary(card,"Browse catalog",v->browse(screen,content,store,source));
        }
        AddonUi.actionRow(content,"Manage sources","Add a repository or pin a publisher key",v->sources(screen,content,store));
    }

    private static void sources(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        page(screen,content,store,"Catalog sources");
        CatalogPreferences prefs=new CatalogPreferences(screen);
        LinearLayout sourceCard=AddonUi.card(content);
        AddonUi.infoRow(sourceCard,"Official catalog","Built-in source; packages are checked against the catalog hash.");
        AddonUi.actionRow(sourceCard,"Add catalog","Commit-pinned raw GitHub catalog.json URL",v -> {
            EditText input=new EditText(screen);
            input.setSingleLine(true);
            SpotifyStyle.style(input);
            new AlertDialog.Builder(screen).setTitle("Add GitHub catalog").setView(input)
                    .setMessage("Only add repositories you trust. Catalog hashes are not publisher signatures.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Add",(d,w)->{
                        try { prefs.add(input.getText().toString().trim()); sources(screen,content,store); }
                        catch(Exception e){ Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show(); }
                    }).show();
        });
        AddonUi.actionRow(sourceCard,"Trusted publisher keys","Pin a public RSA key obtained independently.",v->publisherKeys(screen,content,store));
        for(String source:prefs.sources()) {
            if(source.equals(AddonCatalog.OFFICIAL)) continue;
            LinearLayout card=AddonUi.card(content);
            AddonUi.infoRow(card,AddonSource.publisher(source),"Custom catalog");
            AddonUi.actionRow(card,"Remove source",source,v->new AlertDialog.Builder(screen).setTitle("Remove catalog?")
                    .setMessage("Installed add-ons are kept.").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{
                        try{prefs.remove(source);sources(screen,content,store);}catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
                    }).show());
        }
    }

    private static void publisherKeys(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        page(screen,content,store,"Trusted publisher keys");
        PublisherTrust trust=new PublisherTrust(screen);
        LinearLayout trustCard=AddonUi.card(content);
        AddonUi.infoRow(trustCard,"Signature enforcement","Pinned repositories must provide valid signatures on all future installs and updates. Existing installed versions are not retroactively verified.");
        AddonUi.actionRow(trustCard,"Pin publisher key","Use a separately verified public key, never a private key.",v->{
            LinearLayout fields=SpotifyStyle.column(screen);
            EditText repo=new EditText(screen), key=new EditText(screen);
            repo.setHint("owner/repository");repo.setSingleLine(true);SpotifyStyle.style(repo);
            key.setHint("Base64 SPKI RSA public key");SpotifyStyle.style(key);
            fields.addView(repo);fields.addView(key);
            new AlertDialog.Builder(screen).setTitle("Pin trusted key").setView(fields)
                    .setNegativeButton("Cancel",null).setPositiveButton("Review",(d,w)->{
                        String repository=repo.getText().toString().trim(), encoded=key.getText().toString().trim();
                        try{
                            String fingerprint=PublisherTrust.fingerprint(encoded);
                            new AlertDialog.Builder(screen).setTitle("Verify fingerprint independently")
                                    .setMessage(repository+"\nSHA-256: "+fingerprint)
                                    .setNegativeButton("Cancel",null).setPositiveButton("Trust key",(a,b)->{
                                        try{trust.pin(repository,encoded);publisherKeys(screen,content,store);}
                                        catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
                                    }).show();
                        }catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
                    }).show();
        });
        AddonUi.label(content,"Pinned keys");
        if(trust.keys().isEmpty())AddonUi.empty(content,"No keys pinned","Packages remain manually reviewable until a publisher key is trusted.");
        for(java.util.Map.Entry<String,String> item:trust.keys().entrySet()){
            String fingerprint;
            try{fingerprint=PublisherTrust.fingerprint(item.getValue());}catch(Exception e){fingerprint="Invalid key";}
            LinearLayout card=AddonUi.card(content);
            AddonUi.actionRow(card,item.getKey(),fingerprint,v->new AlertDialog.Builder(screen)
                    .setTitle("Remove trust for "+item.getKey()+"?")
                    .setMessage("Future packages from this repository will no longer require signatures.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{
                        trust.remove(item.getKey());publisherKeys(screen,content,store);
                    }).show());
        }
    }

    private static void browse(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,String source){
        if(!DOWNLOADING.compareAndSet(false,true)){Toast.makeText(screen,"Another request is running",Toast.LENGTH_SHORT).show();return;}
        page(screen,content,store,"Browse add-ons");
        View marker=content.getChildAt(0);
        LinearLayout loading=AddonUi.card(content);
        android.widget.ProgressBar progress=new android.widget.ProgressBar(screen);progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(SpotifyStyle.accent()));
        loading.addView(progress,new LinearLayout.LayoutParams(SpotifyStyle.dp(screen,32),SpotifyStyle.dp(screen,32)));
        AddonUi.infoRow(loading,"Loading catalog","Checking GitHub for available packages.");
        new Thread(()->{
            try{
                String pinned=AddonSource.latest(source);
                AddonCatalog catalog=AddonCatalog.parse(pinned,AddonSource.download(pinned));
                new Handler(Looper.getMainLooper()).post(()->{
                    if(content.isAttachedToWindow() && content.getChildAt(0)==marker)showCatalog(screen,content,store,catalog);
                });
            }catch(Exception error){
                new Handler(Looper.getMainLooper()).post(()->{
                    if(content.isAttachedToWindow() && content.getChildAt(0)==marker){
                        page(screen,content,store,"Browse add-ons");
                        AddonUi.empty(content,"Unable to load catalog",String.valueOf(error.getMessage()));
                        AddonUi.primary(content,"Try again",v->browse(screen,content,store,source));
                    }
                });
            }finally{DOWNLOADING.set(false);}
        },"SpotifyAndroid catalog").start();
    }

    private static void showCatalog(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonCatalog catalog){
        page(screen,content,store,"Browse add-ons");
        AddonUi.infoRow(content,catalog.name,catalog.items.size()+" available");
        EditText search=new EditText(screen);search.setSingleLine(true);search.setHint("Search names, categories, developers");SpotifyStyle.style(search);
        content.addView(search,new LinearLayout.LayoutParams(-1,-2));AddonUi.space(content,10);
        LinearLayout results=SpotifyStyle.column(screen);content.addView(results,new LinearLayout.LayoutParams(-1,-2));
        Runnable refresh=()->{
            results.removeAllViews();String query=search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            int count=0;
            for(AddonCatalog.Item item:catalog.items){
                if(!(item.name+" "+item.description+" "+item.id+" "+item.category+" "+item.developer).toLowerCase(java.util.Locale.ROOT).contains(query))continue;
                count++;LinearLayout card=AddonUi.card(results);
                LinearLayout chips=AddonUi.line(screen);AddonUi.chip(chips,item.category,false);card.addView(chips);
                AddonUi.infoRow(card,item.name,item.description);
                String status="View details";
                for(AddonStore.Entry entry:store.list())if(entry.addon.id.equals(item.id)){
                    status=AddonSource.publisher(entry.source).equals(AddonSource.publisher(item.url))&&item.version>entry.addon.version?"Update available":"Installed";break;
                }
                AddonUi.actionRow(card,status,"v"+item.version+" · "+item.developer,v->catalogDetails(screen,content,store,item));
            }
            if(count==0)AddonUi.empty(results,query.isEmpty()?"No add-ons available yet":"No matching add-ons",query.isEmpty()?"Development examples have been retired from the public marketplace. New production add-ons will appear here.":"Try another search.");
        };
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence t,int start,int count,int after){}
            public void onTextChanged(CharSequence t,int start,int before,int count){refresh.run();}
            public void afterTextChanged(android.text.Editable t){}
        });
        refresh.run();
    }

    private static void catalogDetails(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store, AddonCatalog.Item item) {
        AddonStore.Entry installed=null;
        for(AddonStore.Entry entry:store.list()) if(entry.addon.id.equals(item.id)) installed=entry;
        final AddonStore.Entry expected=installed;
        boolean eligible=installed==null || (item.version>installed.addon.version &&
                AddonSource.publisher(item.url).equals(AddonSource.publisher(installed.source)));
        AlertDialog.Builder dialog=new AlertDialog.Builder(screen).setTitle(item.name)
                .setMessage(item.description+"\nCategory: "+item.category+"\nDeveloper: "+item.developer+"\nChangelog: "+item.changelog+"\nVersion "+item.version+"\nPublisher: "+AddonSource.publisher(item.url)+
                        (installed==null?"":"\nInstalled version: "+installed.addon.version))
                .setNegativeButton("Close",null);
        if(eligible) dialog.setPositiveButton(installed==null?"Review install":"Review update",(d,w)->
                download(screen,content,store,item.url,expected,item));
        dialog.show();
    }

    private static void updates(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        page(screen,content,store,"Updates");
        UpdateCenter center=new UpdateCenter(screen);
        LinearLayout settings=AddonUi.card(content);
        AddonUi.toggleRow(settings,"Automatic update checks","Every six hours while Spotify is running.",center.automatic(),(button,on)->{
            center.setAutomatic(on);
            if(on)UpdateCenter.start(screen);
        });
        AddonUi.toggleRow(settings,"Install signed updates automatically","Off by default. Only enabled, individually opted-in add-ons with the same verified key and no new permissions.",center.autoInstall(),(button,on)->center.setAutoInstall(on));
        AddonUi.infoRow(settings,"Last scan",center.lastScan()==0?"Not checked yet":new java.util.Date(center.lastScan()).toString());
        View marker=content.getChildAt(0);
        AddonUi.primary(settings,center.busy()?"Scan in progress":"Check all updates",v->{
            boolean started=center.request(true,()->new Handler(Looper.getMainLooper()).post(()->{
                if(content.isAttachedToWindow() && content.getChildAt(0)==marker)updates(screen,content,store);
            }));
            Toast.makeText(screen,started?"Checking installed add-ons":"Scan already running or safe mode is on",Toast.LENGTH_SHORT).show();
        });
        AddonUi.actionRow(settings,"Refresh results","Show latest scan results",v->updates(screen,content,store));
        AddonUi.label(content,"Installed packages");
        if(store.list().isEmpty())AddonUi.empty(content,"No updates to check","Installed add-ons will appear here.");
        for(AddonStore.Entry entry:store.list()){
            UpdateCenter.Candidate candidate=center.candidate(entry);
            String status=candidate==null?"Not checked":candidate.status+(candidate.version>entry.addon.version?" · v"+candidate.version:"");
            LinearLayout card=AddonUi.card(content);
            AddonUi.actionRow(card,entry.addon.name,"Installed v"+entry.addon.version+" · "+status,v->
                    download(screen,content,store,entry.source,entry,null));
        }
    }

    private static String permissionDescription(String scope){
        switch(scope){
            case "player.read":return "Read the currently playing track and supported context.";
            case "player.skip":return "Request skipping the current song.";
            case "player.play":return "Request starting a playlist or album.";
            case "playlist.read":return "Read a bounded snapshot of the current playlist.";
            case "library.read":return "Read up to 64 saved playlists and albums.";
            case "events.timer":return "Receive a periodic event while Spotify is running.";
            case "storage.local":return "Keep private add-on data on this device.";
            case "logs.write":return "Write local diagnostic logs.";
            case "notifications.show":return "Show short on-screen notifications.";
            default:return "Additional package permission.";
        }
    }

    private static String permissions(AddonPackage addon) {
        java.util.List<String> scopes = new java.util.ArrayList<>(addon.permissions);
        java.util.Collections.sort(scopes);
        return android.text.TextUtils.join(", ", scopes);
    }

    private interface Change { void run() throws Exception; }

    private static void change(SpicetifySettingsScreen screen, LinearLayout content, Change action) {
        try { action.run(); AddonRuntime.reload(screen); }
        catch (Exception error) { Toast.makeText(screen, error.getMessage(), Toast.LENGTH_LONG).show(); }
        build(screen, content);
    }

    private static void install(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        EditText input = new EditText(screen);
        input.setSingleLine(true);
        input.setHint("https://raw.githubusercontent.com/…");
        SpotifyStyle.style(input);
        new AlertDialog.Builder(screen).setTitle("Install add-on").setView(input)
                .setNegativeButton("Cancel", null).setPositiveButton("Review", (d,w) -> {
                    String source = input.getText().toString().trim();
                    download(screen, content, store, source, null, null);
                }).show();
    }

    private static final java.util.concurrent.atomic.AtomicBoolean DOWNLOADING = new java.util.concurrent.atomic.AtomicBoolean();

    private static void download(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store,
                                 String source, AddonStore.Entry expected, AddonCatalog.Item catalogItem) {
        if (!DOWNLOADING.compareAndSet(false, true)) {
            Toast.makeText(screen, "Another download is running", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(screen, "Checking GitHub", Toast.LENGTH_SHORT).show();
        View marker=content.getChildAt(0);
        new Thread(() -> {
            try {
                String pinned = expected == null || catalogItem != null ? source : AddonSource.latest(source);
                String raw = AddonSource.download(pinned);
                AddonPackage addon = catalogItem == null ? AddonPackage.parse(raw) : catalogItem.verify(raw);
                if (expected != null && !expected.addon.id.equals(addon.id))
                    throw new IllegalArgumentException("Update ID mismatch");
                AddonStore.Entry reviewEntry=expected;
                if(reviewEntry==null)for(AddonStore.Entry installed:store.list())if(installed.addon.id.equals(addon.id))reviewEntry=installed;
                final AddonStore.Entry reviewed=reviewEntry;
                String hash = AddonSource.fingerprint(raw);
                PublisherTrust trust = new PublisherTrust(screen);
                String verifiedKey = trust.check(pinned, raw);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (!content.isAttachedToWindow() || content.getChildAt(0)!=marker) return;
                    if (reviewed != null && addon.version <= reviewed.addon.version) {
                        Toast.makeText(screen, "No newer compatible version", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    page(screen,content,store,"Review package");
                    LinearLayout summary=AddonUi.card(content);
                    AddonUi.infoRow(summary,addon.name,"Version "+addon.version+" · "+addon.runtime);
                    LinearLayout chips=AddonUi.line(screen);
                    AddonUi.chip(chips,verifiedKey==null?"Unverified publisher":"Verified signature",verifiedKey!=null);
                    summary.addView(chips);
                    AddonUi.infoRow(summary,"Publisher",AddonSource.publisher(pinned));
                    AddonUi.infoRow(summary,"Package ID",addon.id);
                    AddonUi.label(content,"Permissions");
                    LinearLayout scopes=AddonUi.card(content);
                    for(String scope:new java.util.TreeSet<>(addon.permissions))
                        AddonUi.infoRow(scopes,scope,permissionDescription(scope));
                    AddonUi.label(content,"Package details");
                    LinearLayout details=AddonUi.card(content);
                    AddonUi.actionRow(details,"Review source","Inspect all downloaded code",v->{
                        android.widget.ScrollView scroll=new android.widget.ScrollView(screen);
                        android.widget.TextView code=AddonUi.body(screen,addon.script==null?addon.json():addon.script);
                        code.setTypeface(android.graphics.Typeface.MONOSPACE);code.setTextIsSelectable(true);
                        code.setPadding(16,16,16,16);scroll.addView(code);
                        new AlertDialog.Builder(screen).setTitle("Package source").setView(scroll).setPositiveButton("Close",null).show();
                    });
                    AddonUi.infoRow(details,"SHA-256 fingerprint",hash);
                    AddonUi.infoRow(details,"Activation","The package installs disabled. Enable it separately after reviewing its permissions.");
                    AddonUi.primary(content,reviewed==null?"Install add-on":"Install update",v->{
                        new AlertDialog.Builder(screen).setTitle("Confirm installation")
                            .setMessage("Install "+addon.name+" v"+addon.version+" disabled?")
                            .setNegativeButton("Cancel",null).setPositiveButton("Install",(d,w)->
                                change(screen,content,()->trust.installReviewed(store,reviewed,addon,pinned,verifiedKey))).show();
                    });
                    AddonUi.actionRow(content,"Cancel","Return to installed add-ons",v->build(screen,content));
                });
            } catch (Exception error) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (content.isAttachedToWindow()) Toast.makeText(screen,
                            "Download failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
                });
            } finally { DOWNLOADING.set(false); }
        }, "SpotifyAndroid add-on download").start();
    }
}
