package app.spicetify.extension.spotify.settings;

import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.widget.Button;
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
        AddonStore store = new AddonStore(screen);
        content.removeAllViews();
        SpotifyStyle.infoRow(content, "Loader 0.6 · APIs 1–4",
                "Isolated JavaScript, marketplace, signed publishers and update discovery.");
        navigation(screen, content, store);
        SpotifyStyle.toggleRow(content, "Safe mode", "Pause all downloaded add-ons without deleting them.",
                store.safeMode(), (button, on) -> change(screen, content, () -> store.setSafeMode(on)));
        SpotifyStyle.actionRow(content, "Install or update from GitHub",
                "Use a commit-pinned raw JSON link. Review the package before installing.", view -> install(screen, content, store));
        SpotifyStyle.actionRow(content, "Refresh status", "Show current add-on state and recent errors.", view -> build(screen, content));
        SpotifyStyle.actionRow(content,"Developer tools","Inspect installed source and recent local logs.",v->developer(screen,content,store));
        SpotifyStyle.actionRow(content,"Reload add-on runtime","Rebuild active listeners without restarting Spotify.",v->{AddonRuntime.reload(screen);Toast.makeText(screen,"Runtime reloaded",Toast.LENGTH_SHORT).show();});
        SpotifyStyle.sectionTitle(content, "Installed add-ons", true);
        if (store.list().isEmpty()) SpotifyStyle.infoRow(content, "No add-ons installed", "Install a compatible rules-v1 or javascript-v1/v2/v3/v4 package.");
        for (AddonStore.Entry entry : store.list()) {
            String id = entry.addon.id;
            SpotifyStyle.toggleRow(content, entry.addon.name, id + " · v" + entry.addon.version +
                    " · " + entry.addon.runtime + " · " + permissions(entry.addon) + (store.safeMode() ? " · paused" : "") + (entry.error.isEmpty() ? "" : "\n" + entry.error),
                    entry.enabled, (button, on) -> {
                        if (!on) change(screen, content, () -> store.setEnabled(id, false));
                        else new AlertDialog.Builder(screen).setTitle("Enable " + entry.addon.name)
                                .setMessage("Grant these permissions? " + permissions(entry.addon) + (entry.addon.permissions.contains("player.play") ? "\nThis add-on can start another playlist or album." : "") + (entry.addon.permissions.contains("player.skip") ? "\nThis add-on can skip the currently playing song." : "") + "\n" + (entry.addon.script != null ? "Runs JavaScript in the Android sandbox, if supported." : "No JavaScript."))
                                .setPositiveButton("Enable", (d, w) -> change(screen, content, () -> store.setEnabledReviewed(entry)))
                                .setNegativeButton("Cancel", (d,w) -> build(screen, content))
                                .setOnCancelListener(d -> build(screen, content)).show();
                    });
            for(AddonPage page:entry.addon.pages)SpotifyStyle.actionRow(content,entry.addon.name+" · "+page.title,"Open custom page",v->customPage(screen,content,store,entry,page));
            if (!entry.addon.settings.isEmpty()) SpotifyStyle.actionRow(content,"Settings: "+entry.addon.name,"Configure this add-on",v->addonSettings(screen,content,store,entry));
            if (!entry.signer.isEmpty()) SpotifyStyle.toggleRow(content,"Auto-update: "+entry.addon.name,"Same signing key, runtime and no new permissions.",entry.autoUpdate,(button,on)->change(screen,content,()->store.setAutoUpdate(entry,on)));
            if (entry.addon.script != null) SpotifyStyle.actionRow(content, "Diagnostics: " + entry.addon.name,
                    entry.runs + " successful events" + (entry.lastRun == 0 ? "" : " · last " + new java.util.Date(entry.lastRun)), v ->
                            new AlertDialog.Builder(screen).setTitle("Diagnostics")
                                    .setMessage("Successful events: " + entry.runs + "\nLast log: " + entry.log +
                                            "\nLast error: " + entry.error).setPositiveButton("Close", null).show());
            if (entry.addon.permissions.contains("storage.local")) SpotifyStyle.actionRow(content, "Clear data: " + entry.addon.name,
                    "Delete this add-on's local storage, including its rollback copy.", v ->
                            new AlertDialog.Builder(screen).setTitle("Clear local data?")
                                    .setPositiveButton("Clear", (d,w) -> change(screen, content, () -> store.clearStorage(id)))
                                    .setNegativeButton("Cancel", null).show());
            SpotifyStyle.actionRow(content, "Check update: " + entry.addon.name,
                    "Look for a newer version at the same GitHub repository path.", v -> download(screen, content, store, entry.source, entry, null));
            if (entry.canRollback) SpotifyStyle.actionRow(content, "Roll back " + entry.addon.name,
                    "Restore previous version, disabled.", v -> change(screen, content, () -> store.rollback(id)));
            SpotifyStyle.actionRow(content, "Remove " + entry.addon.name, AddonSource.publisher(entry.source),
                    v -> new AlertDialog.Builder(screen).setTitle("Remove " + entry.addon.name + "?")
                            .setPositiveButton("Remove", (d,w) -> change(screen, content, () -> store.remove(id)))
                            .setNegativeButton("Cancel", null).show());
        }
    }

    private static void developer(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        page(screen,content,store,"Developer tools");
        SpotifyStyle.infoRow(content,"Local diagnostics","No remote debugging service; source remains commit-pinned and changes require review.");
        for(AddonStore.Entry entry:store.list()){
            SpotifyStyle.actionRow(content,"Source: "+entry.addon.name,entry.source,v->new AlertDialog.Builder(screen)
                    .setTitle(entry.addon.name+" · v"+entry.addon.version)
                    .setMessage(entry.addon.script==null?entry.addon.json():entry.addon.script)
                    .setPositiveButton("Close",null).show());
            SpotifyStyle.actionRow(content,"Logs: "+entry.addon.name,"Last 20 log entries",v->{
                try{new AlertDialog.Builder(screen).setTitle(entry.addon.name+" logs").setMessage(store.diagnosticHistory(entry))
                        .setPositiveButton("Close",null).show();}
                catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
            });
            SpotifyStyle.actionRow(content,"Review latest: "+entry.addon.name,"Download and review a higher version without repatching.",v->download(screen,content,store,entry.source,entry,null));
        }
    }

    private static void customPage(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry,AddonPage model){
        page(screen,content,store,entry.addon.name+" · "+model.title);
        try{
            org.json.JSONObject data=store.settings(entry);
            for(AddonPage.Row row:model.rows){
                if(row.key.isEmpty()){SpotifyStyle.infoRow(content,row.label,row.text);continue;}
                for(AddonSetting setting:entry.addon.settings)if(setting.key.equals(row.key)){
                    Object value=data.get(setting.key);
                    if("toggle".equals(setting.type))
                        SpotifyStyle.toggleRow(content,setting.label,"",Boolean.TRUE.equals(value),(button,on)->saveSetting(screen,content,store,entry,setting.key,on));
                    else SpotifyStyle.actionRow(content,setting.label,String.valueOf(value),v->editSetting(screen,content,store,entry,setting,value));
                }
            }
        }catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();build(screen,content);}
    }

    private static void addonSettings(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store, AddonStore.Entry entry) {
        page(screen,content,store,entry.addon.name+" settings");
        try{
            org.json.JSONObject data=store.settings(entry);
            String previousSection="";
            for(AddonSetting setting:entry.addon.settings){
                if(!setting.section.equals(previousSection) && !setting.section.isEmpty())
                    SpotifyStyle.sectionTitle(content,setting.section,true);
                previousSection=setting.section;
                Object value=data.get(setting.key);
                if("toggle".equals(setting.type))
                    SpotifyStyle.toggleRow(content,setting.label,"",Boolean.TRUE.equals(value),(button,on)->
                            saveSetting(screen,content,store,entry,setting.key,on));
                else SpotifyStyle.actionRow(content,setting.label,String.valueOf(value),v->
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

    private static void navigation(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        LinearLayout row = SpotifyStyle.row(screen);
        for (String tab : new String[]{"Installed", "Marketplace", "Updates", "Sources"}) {
            Button button = new Button(screen);
            button.setText(tab);
            button.setAllCaps(false);
            button.setTextSize(11);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setPadding(0,0,0,0);
            row.addView(button, new LinearLayout.LayoutParams(0, SpotifyStyle.dp(screen,48), 1));
            button.setOnClickListener(v -> {
                switch(tab) {
                    case "Marketplace": marketplace(screen, content, store); break;
                    case "Updates": updates(screen, content, store); break;
                    case "Sources": sources(screen, content, store); break;
                    default: build(screen, content);
                }
            });
        }
        content.addView(row);
    }

    private static void page(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store, String title) {
        content.removeAllViews();
        navigation(screen, content, store);
        SpotifyStyle.sectionTitle(content,title,true);
    }

    private static void marketplace(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        page(screen,content,store,"Marketplace");
        for (String source : new CatalogPreferences(screen).sources())
            SpotifyStyle.actionRow(content,source.equals(AddonCatalog.OFFICIAL) ? "Official add-ons" : AddonSource.publisher(source),
                    "Browse latest GitHub catalog",v -> browse(screen,content,store,source));
    }

    private static void sources(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        page(screen,content,store,"Catalog sources");
        CatalogPreferences prefs=new CatalogPreferences(screen);
        SpotifyStyle.infoRow(content,"Official catalog","Built-in source; packages are checked against the catalog hash.");
        SpotifyStyle.actionRow(content,"Add catalog","Commit-pinned raw GitHub catalog.json URL",v -> {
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
        SpotifyStyle.actionRow(content,"Trusted publisher keys","Pin a public RSA key obtained independently.",v->publisherKeys(screen,content,store));
        for(String source:prefs.sources()) {
            if(source.equals(AddonCatalog.OFFICIAL)) continue;
            SpotifyStyle.actionRow(content,"Remove "+AddonSource.publisher(source),source,v->{
                prefs.remove(source); sources(screen,content,store);
            });
        }
    }

    private static void publisherKeys(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        page(screen,content,store,"Trusted publisher keys");
        PublisherTrust trust=new PublisherTrust(screen);
        SpotifyStyle.infoRow(content,"Signature enforcement","Pinned repositories must provide valid signatures on all future installs and updates. Existing installed versions are not retroactively verified.");
        SpotifyStyle.actionRow(content,"Pin publisher key","Use a separately verified public key, never a private key.",v->{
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
        for(java.util.Map.Entry<String,String> item:trust.keys().entrySet()){
            String fingerprint;
            try{fingerprint=PublisherTrust.fingerprint(item.getValue());}catch(Exception e){fingerprint="Invalid key";}
            SpotifyStyle.actionRow(content,item.getKey(),fingerprint,v->new AlertDialog.Builder(screen)
                    .setTitle("Remove trust for "+item.getKey()+"?")
                    .setMessage("Future packages from this repository will no longer require signatures.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{
                        trust.remove(item.getKey());publisherKeys(screen,content,store);
                    }).show());
        }
    }

    private static void browse(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store, String source) {
        if(!DOWNLOADING.compareAndSet(false,true)) return;
        Toast.makeText(screen,"Loading catalog",Toast.LENGTH_SHORT).show();
        new Thread(()->{
            try {
                String pinned=AddonSource.latest(source);
                AddonCatalog catalog=AddonCatalog.parse(pinned,AddonSource.download(pinned));
                new Handler(Looper.getMainLooper()).post(()->{
                    if(!content.isAttachedToWindow()) return;
                    // Do not replace another page the user navigated to during the request.
                    showCatalog(screen, content, store, catalog);
                });
            } catch(Exception error){
                new Handler(Looper.getMainLooper()).post(()->{
                    if(content.isAttachedToWindow()) Toast.makeText(screen,"Catalog failed: "+error.getMessage(),Toast.LENGTH_LONG).show();
                });
            } finally {DOWNLOADING.set(false);}
        },"SpotifyAndroid catalog").start();
    }

    private static void showCatalog(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store, AddonCatalog catalog) {
        LinearLayout layout = SpotifyStyle.column(screen);
        EditText search = new EditText(screen);
        search.setSingleLine(true);
        search.setHint("Search add-ons");
        SpotifyStyle.style(search);
        layout.addView(search);
        android.widget.ListView list = new android.widget.ListView(screen);
        layout.addView(list,new LinearLayout.LayoutParams(-1,SpotifyStyle.dp(screen,300)));
        java.util.List<AddonCatalog.Item> filtered = new java.util.ArrayList<>();
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(screen,android.R.layout.simple_list_item_1,new java.util.ArrayList<>());
        list.setAdapter(adapter);
        Runnable refresh = () -> {
            String query = search.getText().toString().toLowerCase(java.util.Locale.ROOT).trim();
            filtered.clear();
            adapter.clear();
            for (AddonCatalog.Item item : catalog.items) {
                if (!(item.name+" "+item.description+" "+item.id+" "+item.category+" "+item.developer).toLowerCase(java.util.Locale.ROOT).contains(query)) continue;
                filtered.add(item);
                adapter.add(item.name+" · v"+item.version+" · "+item.category+"\n"+item.description);
            }
            adapter.notifyDataSetChanged();
        };
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence text,int start,int count,int after) {}
            public void onTextChanged(CharSequence text,int start,int before,int count) { refresh.run(); }
            public void afterTextChanged(android.text.Editable text) {}
        });
        refresh.run();
        AlertDialog dialog = new AlertDialog.Builder(screen).setTitle(catalog.name)
                .setView(layout).setNegativeButton("Close",null).create();
        list.setOnItemClickListener((parent,view,index,id)->{
            AddonCatalog.Item item=filtered.get(index);
            dialog.dismiss();
            catalogDetails(screen,content,store,item);
        });
        dialog.show();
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
        SpotifyStyle.toggleRow(content,"Automatic update checks","Every six hours while Spotify is running.",center.automatic(),(button,on)->{
            center.setAutomatic(on);
            if(on)UpdateCenter.start(screen);
        });
        SpotifyStyle.toggleRow(content,"Install signed updates automatically","Off by default. Only enabled, individually opted-in add-ons with the same verified key and no new permissions.",center.autoInstall(),(button,on)->center.setAutoInstall(on));
        SpotifyStyle.infoRow(content,"Last scan",center.lastScan()==0?"Not checked yet":new java.util.Date(center.lastScan()).toString());
        SpotifyStyle.actionRow(content,"Check all now",center.busy()?"Scan in progress":"Check installed add-ons",v->{
            boolean started=center.request(true,()->new Handler(Looper.getMainLooper()).post(()->{
                if(content.isAttachedToWindow())Toast.makeText(screen,"Update scan complete. Refresh the Updates tab.",Toast.LENGTH_SHORT).show();
            }));
            Toast.makeText(screen,started?"Checking installed add-ons":"Scan already running or safe mode is on",Toast.LENGTH_SHORT).show();
        });
        SpotifyStyle.actionRow(content,"Refresh results","Show latest scan results",v->updates(screen,content,store));
        for(AddonStore.Entry entry:store.list()){
            UpdateCenter.Candidate candidate=center.candidate(entry);
            String status=candidate==null?"Not checked":candidate.status+(candidate.version>entry.addon.version?" · v"+candidate.version:"");
            SpotifyStyle.actionRow(content,entry.addon.name,"Installed v"+entry.addon.version+" · "+status,v->
                    download(screen,content,store,entry.source,entry,null));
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
                    if (!content.isAttachedToWindow()) return;
                    if (reviewed != null && addon.version <= reviewed.addon.version) {
                        Toast.makeText(screen, "No newer compatible version", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    new AlertDialog.Builder(screen).setTitle(addon.name + " · v" + addon.version)
                            .setMessage("Publisher: " + AddonSource.publisher(pinned) + "\nID: " + addon.id +
                                    "\nPermissions: " + permissions(addon) + "\nRuntime: " + addon.runtime +
                                    (addon.script == null ? "\nMessage: " + addon.message : "\nJavaScript source:\n" + addon.script) +
                                    "\nSignature: " + (verifiedKey == null ? "Unverified publisher (no pinned key)" : "Verified against pinned publisher key") +
                                    "\nSHA-256 (download fingerprint):\n" + hash +
                                    "\nInstalls disabled. Enable separately after review.")
                            .setNegativeButton("Cancel", null).setPositiveButton("Install", (d,w) ->
                                    change(screen, content, () -> {
                                        trust.installReviewed(store,reviewed,addon,pinned,verifiedKey);
                                    })).show();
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
