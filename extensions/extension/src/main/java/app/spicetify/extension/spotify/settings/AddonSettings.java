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
import app.spicetify.extension.spotify.addons.UpdateCenter;
import app.spicetify.extension.spotify.addons.SetupTransfer;
import app.spicetify.extension.spotify.addons.MarketplacePreferences;
import app.spicetify.extension.spotify.addons.CatalogCache;
import app.spicetify.extension.spotify.addons.SandboxAvailability;
import app.spicetify.extension.spotify.addons.PageShortcuts;
import app.spicetify.extension.spotify.extensions.AddonRuntime;

final class AddonSettings {
    private AddonSettings() {}

    static void build(SpicetifySettingsScreen screen, LinearLayout content) {
        AddonStore store=new AddonStore(screen);
        store.retireDevelopmentFixtures();
        page(screen,content,store,"Installed");
        java.util.List<AddonStore.Entry> entries=store.list();
        int active=0;for(AddonStore.Entry e:entries)if(store.isCurrent(e))active++;
        LinearLayout overview=AddonUi.hero(content,"Your add-ons","Install, run and configure packages in one place.");
        LinearLayout stats=AddonUi.line(screen);
        AddonUi.chip(stats,entries.size()+" installed",false);
        AddonUi.chip(stats,active+" active",active>0);
        overview.addView(stats);
        if(entries.isEmpty())AddonUi.primary(overview,"Explore marketplace",v->marketplace(screen,content,store));
        else AddonUi.actionRow(overview,"Active pages","Open pinned pages and quick controls",v->dashboard(screen,content,store));
        if(store.safeMode())AddonUi.infoRow(overview,"Safe mode is on","All add-on execution is paused.");
        if(!store.recoveryNotice().isEmpty()){AddonUi.infoRow(overview,"Recovery notice",store.recoveryNotice());AddonUi.actionRow(overview,"Dismiss notice","Keep current safety settings",v->{store.clearRecoveryNotice();build(screen,content);});}
        showPinnedPages(screen,content,store);
        AddonUi.label(content,"Library");
        if(entries.isEmpty()){
            AddonUi.empty(content,"No add-ons installed","Browse the marketplace or install from GitHub.");
            return;
        }
        installedLibrary(screen,content,store,entries);
    }

    // Kept on this dialog's content view, not in preferences or a static cache.
    private static final class InstalledSearch {
        String query="";
    }

    private static String installedTerms(String value){
        return java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFKD)
            .replaceAll("\\p{M}+","").toLowerCase(java.util.Locale.ROOT);
    }

    private static void installedLibrary(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,
                                         java.util.List<AddonStore.Entry> entries){
        InstalledSearch state;
        if(content.getTag() instanceof InstalledSearch)state=(InstalledSearch)content.getTag();
        else{state=new InstalledSearch();content.setTag(state);}

        LinearLayout tools=AddonUi.card(content);
        LinearLayout queryRow=AddonUi.line(screen);
        tools.addView(queryRow,new LinearLayout.LayoutParams(-1,-2));
        EditText query=new EditText(screen);
        query.setSingleLine(true);
        query.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        query.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(120)});
        query.setHint("Search installed add-ons");
        SpotifyStyle.style(query);
        query.setText(state.query);
        query.setSelection(query.length());
        queryRow.addView(query,new LinearLayout.LayoutParams(0,-2,1));
        Button clear=AddonUi.button(screen,"Clear",false,v->query.setText(""));
        clear.setContentDescription("Clear installed search");
        LinearLayout.LayoutParams clearParams=new LinearLayout.LayoutParams(-2,AddonUi.dp(screen,48));
        clearParams.setMarginStart(AddonUi.dp(screen,8));
        queryRow.addView(clear,clearParams);
        android.widget.TextView result=AddonUi.body(screen,"");
        result.setPadding(0,AddonUi.dp(screen,8),0,0);
        result.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        tools.addView(result);
        LinearLayout cards=SpotifyStyle.column(screen);
        content.addView(cards,new LinearLayout.LayoutParams(-1,-2));
        java.util.List<LinearLayout> rows=new java.util.ArrayList<>();
        java.util.List<String> terms=new java.util.ArrayList<>();
        for(AddonStore.Entry entry:entries){
            LinearLayout card=AddonUi.card(cards);
            rows.add(card);
            terms.add(installedTerms(entry.addon.name+" "+entry.addon.id+" "+AddonSource.publisher(entry.source)));
            AddonUi.toggleRow(card,entry.addon.name,"v"+entry.addon.version+" • "+AddonSource.publisher(entry.source)
                    +(entry.error.isEmpty()?"":"\n"+entry.error),entry.enabled,(button,on)->
                    toggleAddon(screen,store,entry,on,()->build(screen,content),()->workspace(screen,content,store,entry)));
            LinearLayout chips=AddonUi.line(screen);
            AddonUi.chip(chips,store.safeMode()?"Paused":!entry.blockedReason.isEmpty()?"Blocked":entry.enabled?"Enabled":"Disabled",store.isCurrent(entry));
            if(!entry.blockedReason.isEmpty())AddonUi.infoRow(card,"Cannot run",entry.blockedReason);
            card.addView(chips);
            boolean hasControls=!entry.addon.pages.isEmpty()||!entry.addon.settings.isEmpty();
            AddonUi.primary(card,hasControls?"Open controls":"Manage add-on",v->workspace(screen,content,store,entry));
        }
        LinearLayout empty=AddonUi.card(content);
        AddonUi.infoRow(empty,"No matching add-ons","Search by add-on name, ID, or GitHub repository.");
        Runnable filter=()->{
            String[] words=installedTerms(state.query).trim().split("\\s+");
            int shown=0;
            for(int i=0;i<rows.size();i++){
                boolean match=true;
                for(String word:words)if(!terms.get(i).contains(word)){match=false;break;}
                rows.get(i).setVisibility(match?View.VISIBLE:View.GONE);
                if(match)shown++;
            }
            result.setText("Showing "+shown+" of "+rows.size());
            empty.setVisibility(shown==0?View.VISIBLE:View.GONE);
            clear.setVisibility(state.query.isEmpty()?View.GONE:View.VISIBLE);
        };
        query.addTextChangedListener(new android.text.TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){
                state.query=s.toString();filter.run();
            }
            @Override public void afterTextChanged(android.text.Editable value){}
        });
        content.setFocusableInTouchMode(true);
        content.requestFocus();
        filter.run();
    }

    private static void toggleAddon(SpicetifySettingsScreen screen,AddonStore store,AddonStore.Entry entry,boolean on,Runnable render,Runnable blocked){
        if(!on){change(screen,render,()->store.setEnabled(entry.addon.id,false));return;}
        if(!entry.blockedReason.isEmpty()){
            Toast.makeText(screen,entry.blockedReason,Toast.LENGTH_LONG).show();blocked.run();return;
        }
        new AlertDialog.Builder(screen).setTitle("Enable "+entry.addon.name)
                .setMessage("Grant these permissions? "+permissions(entry.addon)
                        +(entry.addon.permissions.contains("player.play")?"\nThis add-on can start another playlist or album.":"")
                        +(entry.addon.permissions.contains("player.skip")?"\nThis add-on can skip the currently playing song.":"")
                        +"\n"+(entry.addon.script!=null?"Runs JavaScript in the Android sandbox, if supported.":"No JavaScript."))
                .setPositiveButton("Enable",(d,w)->change(screen,render,()->store.setEnabledReviewed(entry)))
                .setNegativeButton("Cancel",(d,w)->render.run())
                .setOnCancelListener(d->render.run()).show();
    }

    private static void loaderSettings(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        page(screen,content,store,"Loader settings");
        AddonUi.label(content,"Safety & recovery");
        LinearLayout safety=AddonUi.card(content);
        AddonUi.toggleRow(safety,"Safe mode","Pause execution without deleting add-ons.",store.safeMode(),(button,on)->change(screen,()->loaderSettings(screen,content,store),()->store.setSafeMode(on)));
        AddonUi.actionRow(safety,"Disable all add-ons","Turn off every add-on and enter safe mode; retain packages and data.",v->new AlertDialog.Builder(screen)
                .setTitle("Disable all add-ons?")
                .setMessage("All add-ons will be turned off. Leave safe mode and enable them individually when ready.")
                .setPositiveButton("Disable all",(d,w)->change(screen,()->loaderSettings(screen,content,store),store::disableAll))
                .setNegativeButton("Cancel",null).show());
        AddonUi.actionRow(safety,"Backup & recovery","Manage an app-private snapshot",v->backupPage(screen,content,store));
        AddonUi.label(content,"Spotify shortcuts");
        LinearLayout controls=AddonUi.card(content);
        AddonUi.toggleRow(controls,"Native add-on shortcuts","Show a launcher on supported Spotify screens.",app.spicetify.extension.spotify.extensions.NativeAddonSurfaces.enabled(screen),(button,on)->change(screen,()->loaderSettings(screen,content,store),()->app.spicetify.extension.spotify.extensions.NativeAddonSurfaces.setEnabled(screen,on)));
        AddonUi.toggleRow(controls,"Home dashboard tile","Requires the Home pins patch and an available shortcut slot.",app.spicetify.extension.spotify.extensions.NativeShortcutControls.homeEnabled(screen),(button,on)->change(screen,()->loaderSettings(screen,content,store),()->app.spicetify.extension.spotify.extensions.NativeShortcutControls.setHomeEnabled(screen,on)));
        AddonUi.toggleRow(controls,"Player action button","Where supported, show a dedicated button instead of relying on shuffle long-press.",app.spicetify.extension.spotify.extensions.NativeShortcutControls.playerEnabled(screen),(button,on)->change(screen,()->loaderSettings(screen,content,store),()->app.spicetify.extension.spotify.extensions.NativeShortcutControls.setPlayerEnabled(screen,on)));
        AddonUi.label(content,"Developer");
        LinearLayout tools=AddonUi.card(content);
        AddonUi.actionRow(tools,"Developer tools","Source inspection and local logs",v->developer(screen,content,store));
        AddonUi.actionRow(tools,"Reload add-on runtime","Refresh active listeners",v->{AddonRuntime.reload(screen);Toast.makeText(screen,"Runtime reloaded",Toast.LENGTH_SHORT).show();});
        AddonUi.infoRow(tools,"Installed developer session",app.spicetify.extension.spotify.addons.InstalledDraftSession.status(screen));
        AddonUi.actionRow(tools,"Stop installed developer session","Discard temporary script and storage",v->{app.spicetify.extension.spotify.addons.InstalledDraftSession.stop();loaderSettings(screen,content,store);});
    }

    private static void showPinnedPages(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        PageShortcuts pins=new PageShortcuts(screen);
        LinearLayout section=SpotifyStyle.column(screen);
        content.addView(section,new LinearLayout.LayoutParams(-1,-2));
        String[] rendered={null};
        Runnable refresh=()->{
            java.util.List<AddonStore.Entry> active=store.list();
            StringBuilder stamp=new StringBuilder();
            for(AddonStore.Entry entry:active)if(store.isCurrent(entry))for(AddonPage model:entry.addon.pages)if(pins.pinned(entry,model))
                stamp.append(entry.addon.id).append(':').append(entry.revision).append(':').append(entry.dependencyStamp).append(':').append(model.title).append(';');
            String next=stamp.toString();if(next.equals(rendered[0]))return;rendered[0]=next;
            section.removeAllViews();
            if(next.isEmpty())return;
            AddonUi.label(section,"Pinned pages");
            LinearLayout card=AddonUi.card(section);
            for(AddonStore.Entry entry:active)if(store.isCurrent(entry))for(AddonPage model:entry.addon.pages)if(pins.pinned(entry,model))
                AddonUi.actionRow(card,model.title,entry.addon.name,v->{
                    if(store.isCurrent(entry))customPage(screen,content,store,entry,model);
                    else refreshPinned(screen,content);
                });
        };
        bindVisible(section,refresh);refresh.run();
    }
    private static void refreshPinned(SpicetifySettingsScreen screen,LinearLayout content){
        Toast.makeText(screen,"Page no longer active",Toast.LENGTH_SHORT).show();build(screen,content);
    }
    private static void dashboard(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        page(screen,content,store,"Add-on dashboard");
        AddonUi.infoRow(content,"Active pages","Pin favorites to the Installed screen, or open an active page. Disabled, blocked and safe-mode add-ons are excluded.");
        PageShortcuts pins=new PageShortcuts(screen);
        AddonUi.actionRow(content,"Clear pinned pages","Remove all shortcuts without changing add-ons",v->new AlertDialog.Builder(screen).setTitle("Clear pinned pages?").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{
            try{pins.clear();dashboard(screen,content,store);}catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
        }).show());
        LinearLayout list=SpotifyStyle.column(screen);content.addView(list,new LinearLayout.LayoutParams(-1,-2));
        String[] rendered={null};
        Runnable refresh=()->{
            java.util.List<AddonStore.Entry> active=new java.util.ArrayList<>();
            StringBuilder stamp=new StringBuilder();
            for(AddonStore.Entry entry:store.list())if(store.isCurrent(entry)&&!entry.addon.pages.isEmpty()){
                active.add(entry);stamp.append(entry.addon.id).append(':').append(entry.revision).append(':').append(entry.dependencyStamp).append(';');
            }
            String next=stamp.toString();if(next.equals(rendered[0]))return;rendered[0]=next;
            list.removeAllViews();
            if(active.isEmpty()){AddonUi.empty(list,"No active pages","Enable a compatible add-on first.");return;}
            for(AddonStore.Entry entry:active){
                LinearLayout card=AddonUi.card(list);AddonUi.infoRow(card,entry.addon.name,"v"+entry.addon.version);
                for(AddonPage model:entry.addon.pages){
                    AddonUi.actionRow(card,model.title,pins.pinned(entry,model)?"Pinned · Open page":"Open page",v->{
                        if(store.isCurrent(entry))customPage(screen,content,store,entry,model);
                        else{Toast.makeText(screen,"Add-on no longer active",Toast.LENGTH_SHORT).show();dashboard(screen,content,store);}
                    });
                    if(entry.addon.permissions.contains("ui.pages"))AddonUi.actionRow(card,"Quick panel",model.title,v->quickPanel(screen,content,store,entry,model));
                }
            }
        };
        bindVisible(list,refresh);refresh.run();
    }

    private static void management(SpicetifySettingsScreen screen,LinearLayout content,LinearLayout parent,AddonStore store,AddonStore.Entry entry){
        String id=entry.addon.id;
        LinearLayout info=parent;
        AddonUi.infoRow(info,"Version "+entry.addon.version,AddonSource.publisher(entry.source)+" · "+entry.addon.runtime);
        AddonUi.infoRow(info,"Permissions",permissions(entry.addon));
        if(!entry.blockedReason.isEmpty())AddonUi.infoRow(info,"Cannot run",entry.blockedReason);
        AddonUi.actionRow(info,"Manage permissions","Review or revoke required capabilities",v->permissionPage(screen,content,store,entry));
        showDependencies(info,entry.addon,entry.source);
        if(!entry.addon.themes.isEmpty())AddonUi.actionRow(info,"Theme palettes","Preview and explicitly copy a palette to your personal theme",v->themePalettes(screen,content,store,entry));
        if(!entry.error.isEmpty())AddonUi.infoRow(info,"Last error",entry.error);
        LinearLayout actions=parent;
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
            if (entry.canRollback) AddonUi.actionRow(actions, "Restore previous installation",
                    "Restore the saved recovery copy, disabled.", v -> change(screen, content, () -> store.rollback(id)));
            AddonUi.actionRow(actions, "Remove add-on", AddonSource.publisher(entry.source),
                    v -> new AlertDialog.Builder(screen).setTitle("Remove " + entry.addon.name + "?")
                            .setPositiveButton("Remove", (d,w) -> change(screen, content, () -> store.remove(id)))
                            .setNegativeButton("Cancel", null).show());
    }

    private static void themePalettes(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry){
        page(screen,content,store,"Theme palettes");
        AddonUi.infoRow(content,"Static colors only","Applying copies a palette into your personal theme. It remains selected independently of the add-on. Choose Spotify in Theme settings to reset.");
        boolean ready=store.isCurrent(entry)&&InstalledPatches.themeColors()&&app.spicetify.extension.spotify.theme.ThemeRuntime.supported();
        for(app.spicetify.extension.spotify.addons.AddonTheme theme:entry.addon.themes){
            LinearLayout card=AddonUi.card(content);
            AddonUi.infoRow(card,theme.name,"Preview of the background, card and accent");
            LinearLayout preview=SpotifyStyle.column(screen);
            preview.setPadding(AddonUi.dp(screen,12),AddonUi.dp(screen,12),AddonUi.dp(screen,12),AddonUi.dp(screen,12));
            preview.setBackground(AddonUi.rounded(screen,theme.background,12));
            preview.addView(SpotifyStyle.text(screen,"Spotify · Theme preview",18,android.graphics.Color.WHITE,SpotifyStyle.Font.BOLD));
            android.widget.TextView surface=SpotifyStyle.text(screen,"Example card and secondary text",14,0xffb3b3b3,SpotifyStyle.Font.REGULAR);
            surface.setPadding(AddonUi.dp(screen,12),AddonUi.dp(screen,16),AddonUi.dp(screen,12),AddonUi.dp(screen,16));
            surface.setBackground(AddonUi.rounded(screen,theme.surface,10));preview.addView(surface);
            android.widget.TextView button=SpotifyStyle.text(screen,"Accent color",16,SpotifyStyle.onColor(theme.accent),SpotifyStyle.Font.BOLD);
            button.setGravity(android.view.Gravity.CENTER);button.setBackground(AddonUi.rounded(screen,theme.accent,24));
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,AddonUi.dp(screen,48));bp.topMargin=AddonUi.dp(screen,12);preview.addView(button,bp);
            card.addView(preview);
            if(ready)AddonUi.primary(card,"Apply as my theme",v->new AlertDialog.Builder(screen).setTitle("Replace current theme?")
                .setMessage("This copies "+theme.name+" into your personal theme and removes any current background image. Spotify may need to restart. Reset anytime in Theme settings. Add-on scripts cannot change themes.")
                .setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,w)->{
                    if(!store.isCurrent(entry)||!InstalledPatches.themeColors()){Toast.makeText(screen,"Palette no longer available",Toast.LENGTH_SHORT).show();return;}
                    if(ThemeSettings.apply(screen,theme.name,theme.selection(entry.addon.name),null))build(screen,content);
                }).show());
            else AddonUi.infoRow(card,"Preview only","Enable this add-on and use the Theme colors patch on Android 11 or newer to apply.");
        }
        AddonUi.actionRow(content,"Back to add-on","Return to management",v->workspace(screen,content,store,entry));
    }
    private static void showDependencies(LinearLayout card,AddonPackage pkg,String source){
        for(app.spicetify.extension.spotify.addons.AddonDependency dep:pkg.dependencies)
            AddonUi.infoRow(card,"Requires "+dep.id,AddonSource.publisher(source)+"/"+dep.path+" · v"+dep.minVersion+"–"+dep.maxVersion);
        if(!pkg.dependencies.isEmpty())AddonUi.infoRow(card,"Dependency policy","Install and enable compatible dependencies separately. No automatic downloads or shared script storage.");
    }
    private static void permissionPage(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry){
        page(screen,content,store,entry.addon.name+" permissions");
        Runnable backToControls=()->workspace(screen,content,store,entry);
        screen.setPageBack(backToControls);
        AddonUi.actionRow(content,"Back to controls","Return to this add-on",v->backToControls.run());
        AddonUi.infoRow(content,"Required capabilities","Revoking any requested capability disables this add-on immediately. Restoring permissions never enables it automatically.");
        LinearLayout card=AddonUi.card(content);
        for(String scope:new java.util.TreeSet<>(entry.addon.permissions)){
            boolean granted=!entry.revokedPermissions.contains(scope);
            AddonUi.infoRow(card,scope,(granted?"Allowed when enabled":"Revoked")+" · "+permissionDescription(scope));
            AddonUi.actionRow(card,granted?"Revoke "+scope:"Restore "+scope,granted?"Disable this add-on and invalidate pending work":"Allow this permission after review",v->
                new AlertDialog.Builder(screen).setTitle(granted?"Revoke permission?":"Restore permission?")
                    .setMessage(scope+" · "+permissionDescription(scope)+"\nThe add-on will remain disabled until explicitly enabled.")
                    .setNegativeButton("Cancel",null).setPositiveButton(granted?"Revoke":"Restore",(d,w)->{
                        try{
                            store.setPermissionReviewed(entry,scope,!granted);AddonRuntime.reload(screen);
                            for(AddonStore.Entry fresh:store.list())if(fresh.addon.id.equals(entry.addon.id)){permissionPage(screen,content,store,fresh);return;}
                            build(screen,content);
                        }catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();build(screen,content);}
                    }).show());
        }
    }
    private static void backupPage(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        page(screen,content,store,"Backup & recovery");
        LinearLayout card=AddonUi.card(content);
        AddonUi.infoRow(card,"Local backup",store.backupSummary());
        AddonUi.infoRow(card,"Privacy","Stored inside Spotify app data; includes installed code, add-on settings and storage. Not portable; uninstalling or clearing Spotify data removes it.");
        AddonUi.actionRow(card,"Create backup","Replace existing local snapshot",v->new AlertDialog.Builder(screen).setTitle("Create local backup?").setMessage("Save all installed add-ons and their settings/storage in this app. Replaces the existing backup.").setNegativeButton("Cancel",null).setPositiveButton("Create",(d,w)->{
            try{store.backup();backupPage(screen,content,store);}catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
        }).show());
        AddonUi.actionRow(card,"Export portable setup","Source URLs only, or optionally include settings",v->exportSetup(screen,store));
        AddonUi.actionRow(card,"Import portable setup","Preview a saved plan; review each download manually",v->importSetup(screen,content,store));
        if(store.hasBackup()){
            AddonUi.actionRow(card,"Restore backup","Replaces installed add-ons; restores them disabled and enables safe mode",v->new AlertDialog.Builder(screen).setTitle("Restore backup?").setMessage("Current add-ons and data will be replaced. All restored add-ons are disabled, and safe mode is enabled.").setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->change(screen,content,store::restoreBackup)).show());
            AddonUi.actionRow(card,"Delete backup","Delete the local recovery snapshot",v->new AlertDialog.Builder(screen).setTitle("Delete backup?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{store.deleteBackup();backupPage(screen,content,store);}).show());
        }
    }

    private static void exportSetup(SpicetifySettingsScreen screen,AddonStore store){
        new AlertDialog.Builder(screen).setTitle("Export setup")
            .setMessage("Export source URLs and package identities only, or also include settings. Settings can contain personal information. No logs, storage, code or credentials are intentionally exported; inspect any settings before sharing.")
            .setNegativeButton("Cancel",null)
            .setNeutralButton("Sources only",(d,w)->showSetupText(screen,store,false))
            .setPositiveButton("Include settings",(d,w)->showSetupText(screen,store,true)).show();
    }
    private static void showSetupText(SpicetifySettingsScreen screen,AddonStore store,boolean includeSettings){
        try{
            String raw=SetupTransfer.export(store,includeSettings);
            android.widget.ScrollView scroll=new android.widget.ScrollView(screen);
            android.widget.TextView text=AddonUi.body(screen,raw);text.setTextIsSelectable(true);text.setTypeface(android.graphics.Typeface.MONOSPACE);scroll.addView(text);
            new AlertDialog.Builder(screen).setTitle("Portable setup JSON").setView(scroll)
                .setNegativeButton("Close",null).setPositiveButton("Copy",(d,w)->{
                    android.content.ClipboardManager clipboard=(android.content.ClipboardManager)screen.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("SpotifyAndroid setup",raw));
                }).show();
        }catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    private static void importSetup(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        EditText text=new EditText(screen);text.setMinLines(5);text.setMaxLines(12);text.setHint("Paste exported setup JSON");
        text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(SetupTransfer.MAX_BYTES)});SpotifyStyle.style(text);
        new AlertDialog.Builder(screen).setTitle("Preview portable setup").setView(text).setNegativeButton("Cancel",null)
            .setPositiveButton("Preview",(d,w)->{
                try{setupPreview(screen,content,store,SetupTransfer.parse(text.getText().toString()));}
                catch(Exception e){Toast.makeText(screen,"Invalid setup: "+e.getMessage(),Toast.LENGTH_LONG).show();}
            }).show();
    }
    private static void setupPreview(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,java.util.List<SetupTransfer.Item> items){
        page(screen,content,store,"Import setup");
        AddonUi.infoRow(content,"Review required","No code runs and nothing is installed from the JSON. Download each exact source, inspect it, confirm installation and enable separately. Existing add-ons are not replaced.");
        java.util.Set<String> installed=new java.util.HashSet<>();for(AddonStore.Entry entry:store.list())installed.add(entry.addon.id);
        for(SetupTransfer.Item item:items){
            LinearLayout card=AddonUi.card(content);
            AddonUi.infoRow(card,item.id,"Version "+item.version+" · "+AddonSource.publisher(item.source));
            AddonUi.infoRow(card,"Source path",AddonSource.path(item.source));
            AddonUi.infoRow(card,"Settings",item.settingsCount()+" values");
            if(installed.contains(item.id))AddonUi.infoRow(card,"Already installed","Skipped to preserve current package and settings");
            else AddonUi.primary(card,"Download & review",v->download(screen,content,store,item.source,null,null,item));
        }
        AddonUi.actionRow(content,"Back to recovery","Return to backup options",v->backupPage(screen,content,store));
    }

    private static void developer(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        page(screen,content,store,"Developer tools");
        AddonUi.infoRow(content,"Local diagnostics","No remote debugging service; source remains commit-pinned and changes require review.");
        String sandboxProblem=SandboxAvailability.problem();
        AddonUi.infoRow(content,"JavaScript sandbox",sandboxProblem==null?"Supported by current WebView; heap and termination limits checked on execution.":sandboxProblem);
        LinearLayout profile=AddonUi.card(content);
        AddonUi.infoRow(profile,"Native playback fields",AddonRuntime.nativeStateDiagnostic());
        AddonUi.infoRow(profile,"Last native queue read",AddonRuntime.nativeQueueDiagnostic());
        AddonUi.infoRow(profile,"Last native list read",AddonRuntime.listPageDiagnostic());
        AddonUi.infoRow(profile,"Last Home dashboard tile check",app.spicetify.extension.spotify.extensions.NativeShortcutControls.homePlacementDiagnostic());
        AddonUi.infoRow(profile,"Last player button check",app.spicetify.extension.spotify.extensions.NativeShortcutControls.playerPlacementDiagnostic());
        AddonUi.infoRow(profile,"Native lyrics status",app.spicetify.extension.spotify.extensions.NativeLyrics.diagnostic());
        AddonUi.infoRow(profile,"Runtime profiler","Dropped dispatches (worker busy): "+app.spicetify.extension.spotify.addons.RuntimeMetrics.droppedEvents());
        AddonUi.infoRow(profile,"Execution budget",app.spicetify.extension.spotify.addons.RuntimeMetrics.skippedSummary()+" · 30 automatic evaluations per package per minute; stop starting new work after 8 seconds per dispatch.");
        AddonUi.infoRow(profile,"Timing","Process-local elapsed evaluation/dispatch time and host worker CPU time. Host CPU excludes the separate WebView JavaScript process; memory attribution unavailable.");
        AddonUi.actionRow(profile,"Live console","Filter recent local log messages and errors",v->consolePage(screen,content,store));
        AddonUi.actionRow(profile,"Android sandbox preview","Test your own package with synthetic events; no installation",v->previewPage(screen,content,store));
        AddonUi.infoRow(profile,"Installed developer session",app.spicetify.extension.spotify.addons.InstalledDraftSession.status(screen));
        AddonUi.actionRow(profile,"Stop installed developer session","Discard the temporary script and values",v->{app.spicetify.extension.spotify.addons.InstalledDraftSession.stop();developer(screen,content,store);});
        AddonUi.actionRow(profile,"Copy privacy-safe diagnostics","Review aggregate counters before copying; excludes add-on names, source URLs, scripts, logs and song data.",v->{
            String report="Loader API: "+AddonPackage.MAX_API+"\nAndroid SDK: "+android.os.Build.VERSION.SDK_INT+
                "\nSafe mode: "+(store.safeMode()?"On":"Off")+"\nSandbox: "+(SandboxAvailability.problem()==null?"Supported (feature limits checked at execution)":"Unavailable")+
                "\nInstalled add-ons: "+store.list().size()+"\nNative playback fields: "+AddonRuntime.nativeStateDiagnostic()+"\nLast native queue read: "+AddonRuntime.nativeQueueDiagnostic()+"\nLast native list read: "+AddonRuntime.listPageDiagnostic()+"\n\n"+app.spicetify.extension.spotify.addons.RuntimeMetrics.redactedReport();
            new AlertDialog.Builder(screen).setTitle("Privacy-safe diagnostics").setMessage(report)
                .setNegativeButton("Close",null).setPositiveButton("Copy",(d,w)->{
                    android.content.ClipboardManager clipboard=(android.content.ClipboardManager)screen.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("SpotifyAndroid diagnostics",report));
                }).show();
        });
        AddonUi.actionRow(profile,"Refresh profiler","Show latest local counters",v->developer(screen,content,store));
        AddonUi.actionRow(profile,"Reset counters","Reset process-local timing samples",v->{app.spicetify.extension.spotify.addons.RuntimeMetrics.reset();developer(screen,content,store);});
        if(store.list().isEmpty())AddonUi.empty(content,"No installed add-ons","Install an add-on to inspect its source and logs.");
        for(AddonStore.Entry entry:store.list()){
            LinearLayout card=AddonUi.card(content);
            AddonUi.infoRow(card,entry.addon.name,"Version "+entry.addon.version);
            AddonUi.infoRow(card,"Profiler",app.spicetify.extension.spotify.addons.RuntimeMetrics.summary(entry.addon.id));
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

    private static void previewPage(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        page(screen,content,store,"Android sandbox preview");
        AddonUi.infoRow(content,"Developer preview","Paste your own trusted JavaScript package. The real Android sandbox evaluates one synthetic event with empty temporary storage and default settings. No installation, native commands, real track data, notifications or persistent output. Safe mode prevents preview execution.");
        EditText raw=new EditText(screen);raw.setHint("Paste addon.json");raw.setMinLines(5);raw.setMaxLines(12);
        raw.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(AddonPackage.MAX_BYTES)});
        SpotifyStyle.style(raw);content.addView(raw,new LinearLayout.LayoutParams(-1,-2));
        final Handler handler=new Handler(Looper.getMainLooper());
        final app.spicetify.extension.spotify.addons.PreviewRefreshGate gate=new app.spicetify.extension.spotify.addons.PreviewRefreshGate();
        android.widget.TextView paired=AddonUi.body(screen,"Not paired. Local HTTPS; temporary credentials.");
        content.addView(paired);
        android.widget.TextView liveOutput=AddonUi.body(screen,"Live preview stopped.");
        liveOutput.setTextIsSelectable(true);liveOutput.setTypeface(android.graphics.Typeface.MONOSPACE);content.addView(liveOutput);
        class DraftRefresh{
            app.spicetify.extension.spotify.addons.DeveloperPair pair;
            boolean watching,applying;
            app.spicetify.extension.spotify.addons.LivePreviewApproval live;
            String lastEvaluated="";
            final Runnable tick=()->refresh(true);
            boolean visible(){return raw.isAttachedToWindow()&&raw.hasWindowFocus()&&raw.isShown();}
            void stop(){
                watching=false;handler.removeCallbacks(tick);gate.invalidate();
                if(live!=null){live.cancel();live=null;liveOutput.setText("Live preview stopped.");}lastEvaluated="";
            }
            void later(){
                handler.removeCallbacks(tick);
                if(watching&&visible())handler.postDelayed(tick,10000);
            }
            void evaluateLive(String response){
                final app.spicetify.extension.spotify.addons.LivePreviewApproval approval=live;
                if(approval==null||!approval.active()||!watching||!visible())return;
                try{
                    AddonPackage pkg=AddonPackage.parse(response);
                    if(!approval.allows(pkg)){stop();liveOutput.setText("Manifest changed. Review the new draft before restarting live preview.");return;}
                    String hash=AddonSource.fingerprint(response);
                    if(hash.equals(lastEvaluated))return;
                    boolean accepted=app.spicetify.extension.spotify.addons.ScriptDispatcher.preview(screen,pkg,approval.event,approval::active,result->{
                        if(live!=approval||!approval.active()||!visible()||store.safeMode()||!response.contentEquals(raw.getText()))return;
                        liveOutput.setText("Synthetic event: "+approval.event+"\nSHA-256: "+hash+"\n"+result);
                    });
                    if(accepted){lastEvaluated=hash;liveOutput.setText("Evaluating synthetic event…");}
                    else liveOutput.setText("Runtime busy; will retry the unchanged draft on the next visible refresh.");
                }catch(Exception error){stop();liveOutput.setText("Invalid draft. Review before restarting live preview.");}
            }
            void refresh(boolean fromWatch){
                if(fromWatch&&(!watching||!visible())){stop();return;}
                if(pair==null||pair.expired()){
                    stop();pair=null;paired.setText("Pairing unavailable or expired. Pair with your PC again.");return;
                }
                if(store.safeMode()){stop();paired.setText("Draft refresh stopped by safe mode.");return;}
                long ticket=gate.begin();
                if(ticket<0){if(fromWatch)later();else Toast.makeText(screen,"Preview request already running",Toast.LENGTH_SHORT).show();return;}
                final app.spicetify.extension.spotify.addons.DeveloperPair selected=pair;
                new Thread(()->{
                    String fetched=null;
                    try{fetched=selected.fetch();}catch(Exception ignored){}
                    final String response=fetched;
                    handler.post(()->{
                        boolean fresh=gate.finish(ticket);
                        if(!fresh||selected!=pair||!visible()||store.safeMode()||selected.expired()){
                            if(fromWatch&&watching)later();return;
                        }
                        if(response==null){
                            stop();paired.setText("Refresh failed. Check the PC server, draft validity and connection; restart watching manually.");return;
                        }
                        if(!response.equals(raw.getText().toString())){
                            applying=true;
                            try{raw.setText(response);}finally{applying=false;}
                        }
                        paired.setText((watching?"Watching PC draft · ":"Paired draft refreshed · ")+"SHA-256 "+AddonSource.fingerprint(response));
                        evaluateLive(response);later();
                    });
                },"SpotifyAndroid local preview").start();
            }
        }
        final DraftRefresh draft=new DraftRefresh();
        raw.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                if(!draft.applying){
                    boolean wasWatching=draft.watching;draft.stop();
                    if(wasWatching)paired.setText("Watch stopped because you edited the local draft.");
                }
            }
            public void afterTextChanged(android.text.Editable e){}
        });
        final android.view.ViewTreeObserver.OnWindowFocusChangeListener focus=hasFocus->{
            if(!hasFocus&&draft.watching){draft.stop();paired.setText("Watch paused. Start again when the preview is visible.");}
        };
        raw.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View view){view.getViewTreeObserver().addOnWindowFocusChangeListener(focus);}
            public void onViewDetachedFromWindow(View view){
                if(view.getViewTreeObserver().isAlive())view.getViewTreeObserver().removeOnWindowFocusChangeListener(focus);
                draft.stop();draft.pair=null;
            }
        });
        if(raw.isAttachedToWindow())raw.getViewTreeObserver().addOnWindowFocusChangeListener(focus);
        AddonUi.actionRow(content,"Pair with local PC","Paste the private code printed by the SDK pairing server",v->{
            draft.stop();
            EditText code=new EditText(screen);code.setHint("Pairing JSON");code.setMaxLines(5);
            code.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            code.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1024)});SpotifyStyle.style(code);
            new AlertDialog.Builder(screen).setTitle("Pair trusted local developer server")
                .setMessage("Use a code you generated on your own PC. This only fetches preview source; no installation or execution.")
                .setView(code).setNegativeButton("Cancel",null).setPositiveButton("Pair",(d,w)->{
                    try{draft.pair=app.spicetify.extension.spotify.addons.DeveloperPair.parse(code.getText().toString());paired.setText("Paired to "+draft.pair.host+":"+draft.pair.port+" · refresh manually or watch draft");}
                    catch(Exception error){Toast.makeText(screen,"Invalid pairing code",Toast.LENGTH_LONG).show();}
                    finally{code.setText("");}
                }).show();
        });
        AddonUi.actionRow(content,"Refresh paired package","Download the latest local file into this editor",v->{draft.stop();draft.refresh(false);});
        AddonUi.actionRow(content,"Watch PC draft","Opt-in refresh every 10 seconds while this editor is visible. Never execute or install.",v->{
            if(draft.pair==null||draft.pair.expired()){paired.setText("Pair with your PC first.");return;}
            if(store.safeMode()){paired.setText("Turn off safe mode before watching.");return;}
            draft.stop();draft.watching=true;paired.setText("Watching PC draft · waiting for source");draft.refresh(true);
        });
        AddonUi.actionRow(content,"Watch and run synthetic preview","Opt-in live evaluation for your trusted PC draft; script-only changes, no installation",v->{
            draft.stop();
            if(draft.pair==null||draft.pair.expired()){paired.setText("Pair and refresh your PC draft first.");return;}
            if(store.safeMode()){paired.setText("Turn off safe mode before live preview.");return;}
            try{
                String reviewed=raw.getText().toString();
                AddonPackage pkg=AddonPackage.parse(reviewed);
                String[] events=app.spicetify.extension.spotify.addons.PreviewFixture.events(pkg).toArray(new String[0]);
                int[] selected={0};
                new AlertDialog.Builder(screen).setTitle("Live synthetic event").setSingleChoiceItems(events,0,(d,w)->selected[0]=w).setNegativeButton("Cancel",null).setPositiveButton("Review",(d,w)->{
                    String event=events[selected[0]];
                    new AlertDialog.Builder(screen).setTitle("Run trusted draft on every script edit?")
                        .setMessage(pkg.name+" · "+event+"\nPermissions: "+permissions(pkg)+"\nOnly script-only edits of this exact manifest while this page is visible. Synthetic inputs, empty temporary storage, no real commands, network resources, installation or persistent output.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Start",(d2,w2)->{
                            try{
                                if(!raw.isAttachedToWindow()||!reviewed.contentEquals(raw.getText())||store.safeMode()||draft.pair==null||draft.pair.expired())return;
                                draft.live=new app.spicetify.extension.spotify.addons.LivePreviewApproval(pkg,event);
                                draft.watching=true;liveOutput.setText("Live preview approved; fetching current draft.");
                                final app.spicetify.extension.spotify.addons.LivePreviewApproval approved=draft.live;
                                handler.postDelayed(()->{if(draft.live==approved&&approved.active()){if(draft.visible())draft.refresh(true);else draft.stop();}},500);
                            }catch(Exception error){draft.stop();liveOutput.setText("Preview approval failed.");}
                        }).show();
                }).show();
            }catch(Exception error){liveOutput.setText("Load a valid trusted JavaScript draft first.");}
        });
        AddonUi.actionRow(content,"Stop watching","Keep the current draft; no further automatic preview refresh",v->{draft.stop();paired.setText("Watch stopped. Draft retained.");});
        AddonUi.actionRow(content,"Start installed developer session","Temporarily run script-only edits of an enabled read-only package against real events",v->{
            draft.stop();
            try{
                final String reviewed=raw.getText().toString();
                AddonPackage pkg=AddonPackage.parse(reviewed);
                final app.spicetify.extension.spotify.addons.DeveloperPair pair=draft.pair;
                if(pair==null||pair.expired())throw new IllegalArgumentException("Pair and refresh your trusted PC draft first");
                AddonStore.Entry installed=null;
                for(AddonStore.Entry entry:store.list())if(entry.addon.id.equals(pkg.id)){installed=entry;break;}
                final AddonStore.Entry selected=installed;
                if(selected==null||!store.isCurrent(selected)||!app.spicetify.extension.spotify.addons.InstalledDraftSession.compatible(selected.addon,pkg))
                    throw new IllegalArgumentException("An enabled read-only installed package with the exact same manifest (except script) is required");
                new AlertDialog.Builder(screen).setTitle("Start temporary installed developer session?")
                    .setMessage(pkg.name+" · "+pair.host+":"+pair.port+"\nPermissions: "+permissions(pkg)+
                        "\n\nFor up to 15 minutes, your paired PC can replace only this package's in-memory script while Spotify is foregrounded. Real permitted events/settings are used, but storage starts empty and is discarded. No network, native commands, account writes, notifications or package installation. Leaving Spotify, changing the manifest or installed revision, safe mode, pairing expiry or connection failure stops the session. Stop anytime from Installed or Developer tools.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Start session",(d,w)->{
                        try{
                            if(!raw.isAttachedToWindow()||!reviewed.contentEquals(raw.getText())||pair!=draft.pair||!store.isCurrent(selected))return;
                            app.spicetify.extension.spotify.addons.InstalledDraftSession.start(screen,selected,pkg,pair);
                            paired.setText("Installed developer session active. Open the installed custom page or play a track; stop from Installed.");
                        }catch(Exception e){Toast.makeText(screen,"Session not started: "+e.getMessage(),Toast.LENGTH_LONG).show();}
                    }).show();
            }catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
        });
        AddonUi.actionRow(content,"Stop installed developer session","Discard temporary script and storage",v->{app.spicetify.extension.spotify.addons.InstalledDraftSession.stop();paired.setText("Installed developer session stopped.");});
        AddonUi.actionRow(content,"Forget pairing","Forget temporary credentials and clear preview source",v->{draft.stop();app.spicetify.extension.spotify.addons.InstalledDraftSession.stop();draft.pair=null;raw.setText("");paired.setText("Not paired.");});
        AddonUi.actionRow(content,"Compare with installed add-on","Review version, permission changes and manifest sections without installing",v->{
            draft.stop();
            try{
                String input=raw.getText().toString();
                AddonPackage candidate=AddonPackage.parse(input);
                AddonStore.Entry installed=null;
                for(AddonStore.Entry entry:store.list())if(entry.addon.id.equals(candidate.id)){installed=entry;break;}
                if(installed==null){Toast.makeText(screen,"No installed add-on with this package ID",Toast.LENGTH_LONG).show();return;}
                String report=app.spicetify.extension.spotify.addons.DraftComparison.describe(installed.addon,candidate)+
                    "\n\nInstalled source: "+installed.source+"\nDraft SHA-256: "+AddonSource.fingerprint(input);
                android.widget.ScrollView scroll=new android.widget.ScrollView(screen);
                android.widget.TextView output=AddonUi.body(screen,report);output.setTextIsSelectable(true);scroll.addView(output);
                new AlertDialog.Builder(screen).setTitle("Draft comparison").setView(scroll).setPositiveButton("Close",null).show();
            }catch(Exception error){Toast.makeText(screen,"Invalid draft: "+error.getMessage(),Toast.LENGTH_LONG).show();}
        });
        AddonUi.primary(content,"Validate & review preview",v->{
            draft.stop();
            try{
                final String reviewedDraft=raw.getText().toString();
                AddonPackage pkg=AddonPackage.parse(reviewedDraft);
                if(pkg.script==null)throw new IllegalArgumentException("JavaScript packages only");
                java.util.List<String> events=app.spicetify.extension.spotify.addons.PreviewFixture.events(pkg);
                String[] choices=events.toArray(new String[0]);
                int[] selected={0};
                new AlertDialog.Builder(screen).setTitle("Select synthetic event")
                    .setSingleChoiceItems(choices,0,(d,w)->selected[0]=w).setNegativeButton("Cancel",null)
                    .setPositiveButton("Review",(d,w)->{
                        String event=choices[selected[0]];
                        new AlertDialog.Builder(screen).setTitle("Run trusted local code?")
                            .setMessage(pkg.name+" · API "+pkg.api+" · "+event+"\nPermissions: "+permissions(pkg)+"\nThis does not install or activate the package. Output commands are displayed only.")
                            .setNegativeButton("Cancel",null).setPositiveButton("Run preview",(d2,w2)->{
                                if(store.safeMode()){Toast.makeText(screen,"Turn off safe mode to run a preview",Toast.LENGTH_LONG).show();return;}
                                if(!raw.isAttachedToWindow()||!reviewedDraft.equals(raw.getText().toString())){Toast.makeText(screen,"Draft changed; review again",Toast.LENGTH_LONG).show();return;}
                                View marker=content.getChildAt(0);
                                boolean accepted=app.spicetify.extension.spotify.addons.ScriptDispatcher.preview(screen,pkg,event,result->{
                                    if(!content.isAttachedToWindow()||content.getChildAt(0)!=marker)return;
                                    android.widget.ScrollView scroll=new android.widget.ScrollView(screen);
                                    android.widget.TextView output=AddonUi.body(screen,result);output.setTextIsSelectable(true);output.setTypeface(android.graphics.Typeface.MONOSPACE);scroll.addView(output);
                                    new AlertDialog.Builder(screen).setTitle("Synthetic preview result").setView(scroll).setPositiveButton("Close",null).show();
                                });
                                Toast.makeText(screen,accepted?"Preview requested":"Preview unavailable or runtime busy",Toast.LENGTH_SHORT).show();
                            }).show();
                    }).show();
            }catch(Exception error){Toast.makeText(screen,"Invalid preview package: "+error.getMessage(),Toast.LENGTH_LONG).show();}
        });
        AddonUi.actionRow(content,"Back to developer tools","Leave preview",v->developer(screen,content,store));
    }

    private static void consolePage(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store){
        page(screen,content,store,"Live console");
        AddonUi.infoRow(content,"Local logs","Refreshes every two seconds while this page is attached. No remote logging or unrestricted JavaScript console.");
        java.util.List<AddonStore.Entry> entries=store.list();
        String[] ids=new String[entries.size()+1],names=new String[entries.size()+1];
        ids[0]="";names[0]="All add-ons";
        for(int i=0;i<entries.size();i++){ids[i+1]=entries.get(i).addon.id;names[i+1]=entries.get(i).addon.name;}
        int[] selected={0};
        LinearLayout filters=AddonUi.card(content);
        android.widget.TextView selection=AddonUi.body(screen,names[0]);filters.addView(selection);
        EditText search=new EditText(screen);search.setSingleLine(true);search.setHint("Filter log messages");SpotifyStyle.style(search);filters.addView(search);
        LinearLayout output=AddonUi.card(content);
        android.widget.TextView logs=AddonUi.body(screen,"No log history");logs.setTextIsSelectable(true);logs.setTypeface(android.graphics.Typeface.MONOSPACE);output.addView(logs);
        Runnable refresh=()->{
            String query=search.getText().toString().toLowerCase(java.util.Locale.ROOT);
            StringBuilder text=new StringBuilder();
            for(AddonStore.Entry entry:store.list()){
                if(selected[0]!=0&&!ids[selected[0]].equals(entry.addon.id))continue;
                try{
                    String history=store.diagnosticHistory(entry);
                    if(!entry.error.isEmpty())history+="\nERROR: "+entry.error;
                    for(String line:history.split("\n")){
                        if(line.isEmpty()||"No log history".equals(line))continue;
                        String full=entry.addon.name+": "+line;
                        if(full.toLowerCase(java.util.Locale.ROOT).contains(query)&&text.length()+full.length()<16000)text.append(full).append('\n');
                    }
                }catch(Exception ignored){}
            }
            String value=text.length()==0?"No matching log entries":text.toString();
            if(!value.contentEquals(logs.getText()))logs.setText(value);
        };
        AddonUi.actionRow(filters,"Add-on filter","Select a package",v->new AlertDialog.Builder(screen).setTitle("Show logs").setSingleChoiceItems(names,selected[0],(d,w)->{selected[0]=w;selection.setText(names[w]);d.dismiss();refresh.run();}).setNegativeButton("Cancel",null).show());
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence t,int start,int count,int after){}
            public void onTextChanged(CharSequence t,int start,int before,int count){refresh.run();}
            public void afterTextChanged(android.text.Editable t){}
        });
        bindVisible(output,refresh);refresh.run();
    }

    /** One scrollable control surface per package; no navigation between page rows and settings. */
    private static void workspace(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry){
        page(screen,content,store,entry.addon.name,"Installed","");
        LinearLayout header=AddonUi.card(content);
        Runnable render=()->{
            for(AddonStore.Entry fresh:store.list())if(fresh.addon.id.equals(entry.addon.id)){workspace(screen,content,store,fresh);return;}
            build(screen,content);
        };
        AddonUi.toggleRow(header,"Enable add-on",entry.addon.name,entry.enabled,(button,on)->
                toggleAddon(screen,store,entry,on,render,()->workspace(screen,content,store,entry)));
        if(store.list().stream().filter(e->!e.addon.pages.isEmpty()||!e.addon.settings.isEmpty()).limit(2).count()>1)
            AddonUi.actionRow(header,"Switch add-on",entry.addon.name,v->{
            java.util.List<AddonStore.Entry> choices=new java.util.ArrayList<>();
            for(AddonStore.Entry e:store.list())if(!e.addon.pages.isEmpty()||!e.addon.settings.isEmpty())choices.add(e);
            if(choices.isEmpty()){build(screen,content);return;}
            String[] names=new String[choices.size()];int selected=-1;
            for(int i=0;i<choices.size();i++){
                AddonStore.Entry e=choices.get(i);names[i]=e.addon.name+(store.isCurrent(e)?"":" (inactive)");
                if(e.addon.id.equals(entry.addon.id))selected=i;
            }
            new AlertDialog.Builder(screen).setTitle("Switch add-on").setSingleChoiceItems(names,selected,(d,w)->{
                d.dismiss();workspace(screen,content,store,choices.get(w));
            }).setNegativeButton("Cancel",null).show();
        });
        LinearLayout badges=AddonUi.line(screen);
        AddonUi.chip(badges,"v"+entry.addon.version,false);
        AddonUi.chip(badges,store.isCurrent(entry)?"Active":"Inactive",store.isCurrent(entry));
        header.addView(badges);
        if(!entry.blockedReason.isEmpty())AddonUi.infoRow(header,"Cannot run",entry.blockedReason);
        else if(!store.isCurrent(entry)&&!entry.addon.pages.isEmpty())AddonUi.infoRow(header,"Actions unavailable","Enable this add-on and turn off safe mode to run its actions.");
        developerSessionBanner(screen,content,entry);
        if(!entry.addon.pages.isEmpty()||!entry.addon.settings.isEmpty()){
            LinearLayout options=AddonUi.disclosure(content,"Manage add-on","Permissions, manual updates and recovery");
            management(screen,content,options,store,entry);
        }else management(screen,content,AddonUi.card(content),store,entry);
        java.util.Set<String> shownSettings=new java.util.HashSet<>();
        try{
            org.json.JSONObject data=store.settings(entry);
            for(AddonPage model:entry.addon.pages){
                AddonUi.label(content,model.title);
                LinearLayout form=AddonUi.card(content);
                for(AddonPage.Row row:model.rows){
                    if("info".equals(row.type)){AddonUi.infoRow(form,row.label,row.text);continue;}
                    if(!"setting".equals(row.type)){dynamicRow(screen,form,store,entry,row);continue;}
                    for(AddonSetting setting:entry.addon.settings)if(setting.key.equals(row.key)&&shownSettings.add(setting.key))
                        workspaceSetting(screen,content,form,store,entry,setting,data.get(setting.key));
                }
            }
            LinearLayout remaining=null;
            String section=null;
            for(AddonSetting setting:entry.addon.settings)if(shownSettings.add(setting.key)){
                if(remaining==null){AddonUi.label(content,"Settings");remaining=AddonUi.card(content);}
                if(!setting.section.equals(section)&&!setting.section.isEmpty())AddonUi.label(remaining,setting.section);
                section=setting.section;
                workspaceSetting(screen,content,remaining,store,entry,setting,data.get(setting.key));
            }
        }catch(Exception e){AddonUi.infoRow(content,"Controls unavailable","The package changed. Open it again from Installed.");}
        if(store.isCurrent(entry)&&!entry.addon.pages.isEmpty()){
            LinearLayout pins=AddonUi.disclosure(content,"Page shortcuts","Pin specific pages to Installed");
            PageShortcuts shortcuts=new PageShortcuts(screen);
            for(AddonPage model:entry.addon.pages){
                boolean pinned=shortcuts.pinned(entry,model);
                AddonUi.actionRow(pins,(pinned?"Unpin ":"Pin ")+model.title,"Shortcut on Installed",v->{
                    try{if(!store.isCurrent(entry)){refreshPinned(screen,content);return;}shortcuts.setPinned(entry,model,!pinned);workspace(screen,content,store,entry);}
                    catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
                });
            }
        }
    }
    private static void workspaceSetting(SpicetifySettingsScreen screen,LinearLayout content,LinearLayout form,AddonStore store,AddonStore.Entry entry,AddonSetting setting,Object value){
        java.util.function.Consumer<Object> save=next->saveSettingAndReturn(screen,content,store,entry,setting.key,next,fresh->workspace(screen,content,store,fresh));
        if("toggle".equals(setting.type))AddonUi.toggleRow(form,setting.label,"",Boolean.TRUE.equals(value),(button,on)->save.accept(on));
        else AddonUi.actionRow(form,setting.label,String.valueOf(value),v->editSetting(screen,setting,value,save));
    }
    /** Keep the current screen and scroll position when a setting changes its revision. */
    private static void saveSettingAndReturn(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry,String key,Object value,java.util.function.Consumer<AddonStore.Entry> render){
        android.view.ViewParent parent=content.getParent();
        android.widget.ScrollView scroll=parent instanceof android.widget.ScrollView?(android.widget.ScrollView)parent:null;
        int y=scroll==null?0:scroll.getScrollY();
        try{
            store.setSetting(entry,key,value);AddonRuntime.reload(screen);
            for(AddonStore.Entry fresh:store.list())if(fresh.addon.id.equals(entry.addon.id)){
                render.accept(fresh);if(scroll!=null)scroll.post(()->scroll.scrollTo(0,y));return;
            }
        }catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();
            for(AddonStore.Entry fresh:store.list())if(fresh.addon.id.equals(entry.addon.id)){
                render.accept(fresh);if(scroll!=null)scroll.post(()->scroll.scrollTo(0,y));return;
            }
        }
        build(screen,content);
    }

    private static void customPage(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry,AddonPage model){
        page(screen,content,store,entry.addon.name+" · "+model.title);
        developerSessionBanner(screen,content,entry);
        if(store.isCurrent(entry)){
            PageShortcuts pins=new PageShortcuts(screen);
            boolean pinned=pins.pinned(entry,model);
            LinearLayout shortcuts=AddonUi.card(content);
            AddonUi.actionRow(shortcuts,pinned?"Unpin page":"Pin page","Shortcut on the Installed screen",v->{
                try{if(!store.isCurrent(entry)){refreshPinned(screen,content);return;}pins.setPinned(entry,model,!pinned);customPage(screen,content,store,entry,model);}
                catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
            });
            if(entry.addon.permissions.contains("ui.pages"))AddonUi.actionRow(shortcuts,"Open quick panel","View live values and actions in a bottom sheet",v->quickPanel(screen,content,store,entry,model));
        }
        LinearLayout form=AddonUi.card(content);
        try{
            org.json.JSONObject data=store.settings(entry);
            for(AddonPage.Row row:model.rows){
                if("info".equals(row.type)){AddonUi.infoRow(form,row.label,row.text);continue;}
                if(!"setting".equals(row.type)){dynamicRow(screen,form,store,entry,row);continue;}
                for(AddonSetting setting:entry.addon.settings)if(setting.key.equals(row.key)){
                    Object value=data.get(setting.key);
                    java.util.function.Consumer<Object> save=next->saveSettingAndReturn(screen,content,store,entry,setting.key,next,fresh->{
                        for(AddonPage page:fresh.addon.pages)if(page.title.equals(model.title)){customPage(screen,content,store,fresh,page);return;}
                        workspace(screen,content,store,fresh);
                    });
                    if("toggle".equals(setting.type))AddonUi.toggleRow(form,setting.label,"",Boolean.TRUE.equals(value),(button,on)->save.accept(on));
                    else AddonUi.actionRow(form,setting.label,String.valueOf(value),v->editSetting(screen,setting,value,save));
                }
            }
        }catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();build(screen,content);}
    }

    private static void developerSessionBanner(SpicetifySettingsScreen screen,LinearLayout root,AddonStore.Entry entry){
        android.widget.TextView text=AddonUi.body(screen,"");root.addView(text);
        bindVisible(text,()->{
            String status=app.spicetify.extension.spotify.addons.InstalledDraftSession.status(entry);
            text.setText(status.isEmpty()?"":status+" · Temporary values only");
            // Keep the marker attached for future changes while this page is open.
        });
    }

    /** Host-owned sheet: no custom views, navigation hooks or arbitrary Android access. */
    private static void quickPanel(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonStore.Entry entry,AddonPage model){
        if(!store.isCurrent(entry)||!entry.addon.permissions.contains("ui.pages")||!entry.addon.pages.contains(model)){
            Toast.makeText(screen,"Page unavailable",Toast.LENGTH_SHORT).show();return;
        }
        android.app.Dialog sheet=new android.app.Dialog(screen);
        LinearLayout root=SpotifyStyle.column(screen);
        root.setBackground(AddonUi.rounded(screen,SpotifyStyle.background(),20));
        root.setPadding(AddonUi.dp(screen,18),AddonUi.dp(screen,18),AddonUi.dp(screen,18),AddonUi.dp(screen,12));
        AddonUi.heading(root,model.title,entry.addon.name+" · Quick panel");
        developerSessionBanner(screen,root,entry);
        android.widget.ScrollView scroll=new android.widget.ScrollView(screen);
        LinearLayout rows=SpotifyStyle.column(screen);scroll.addView(rows);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        boolean settings=false;
        for(AddonPage.Row row:model.rows){
            if("info".equals(row.type))AddonUi.infoRow(rows,row.label,row.text);
            else if("setting".equals(row.type))settings=true;
            else dynamicRow(screen,rows,store,entry,row);
        }
        if(settings)AddonUi.infoRow(rows,"Settings","Open the full page to edit settings.");
        AddonUi.actionRow(root,"Open full page","All settings and actions",v->{sheet.dismiss();if(store.isCurrent(entry))customPage(screen,content,store,entry,model);});
        AddonUi.primary(root,"Close",v->sheet.dismiss());
        sheet.setContentView(root);
        android.view.Window window=sheet.getWindow();
        if(window!=null){
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            window.setGravity(android.view.Gravity.BOTTOM);
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.5f);
        }
        sheet.show();
        if(window!=null)window.setLayout(-1,Math.min(AddonUi.dp(screen,560),Math.round(screen.getResources().getDisplayMetrics().heightPixels*0.72f)));
        bindVisible(root,()->{if(!store.isCurrent(entry)||!content.isAttachedToWindow())sheet.dismiss();});
        View.OnAttachStateChangeListener parentListener=new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){sheet.dismiss();}
        };
        content.addOnAttachStateChangeListener(parentListener);
        sheet.setOnDismissListener(d->content.removeOnAttachStateChangeListener(parentListener));
    }

    private static void dynamicRow(SpicetifySettingsScreen screen,LinearLayout parent,AddonStore store,AddonStore.Entry entry,AddonPage.Row row){
        if("action".equals(row.type)){
            Button button=AddonUi.button(screen,row.label,true,v->{
                if(!store.isCurrent(entry)){Toast.makeText(screen,"Enable the add-on and turn off safe mode first",Toast.LENGTH_SHORT).show();return;}
                Runnable invoke=()->AddonRuntime.pageAction(screen,entry,row.key,accepted->Toast.makeText(screen,accepted?"Action requested":"Unavailable or runtime busy; play a track and retry",Toast.LENGTH_SHORT).show());
                app.spicetify.extension.spotify.addons.NetworkResource resource=app.spicetify.extension.spotify.addons.NetworkResource.forAction(entry.addon,row.key);
                if(resource==null)invoke.run();
                else new AlertDialog.Builder(screen).setTitle("Allow this HTTPS request?")
                    .setMessage(resource.url+"\n\nThe server receives your public network address. No track data, cookies or Spotify credentials are sent. The response is available to this add-on for this action.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Fetch",(d,w)->{if(v.isAttachedToWindow()&&store.isCurrent(entry))invoke.run();}).show();
            });
            LinearLayout.LayoutParams actionParams=new LinearLayout.LayoutParams(-1,-2);actionParams.topMargin=AddonUi.dp(screen,5);actionParams.bottomMargin=AddonUi.dp(screen,5);
            button.setMinHeight(AddonUi.dp(screen,48));parent.addView(button,actionParams);
            bindVisible(button,()->button.setEnabled(store.isCurrent(entry)));return;
        }
        LinearLayout box=SpotifyStyle.column(screen);
        box.setPadding(0,AddonUi.dp(screen,8),0,AddonUi.dp(screen,8));
        box.addView(AddonUi.title(screen,row.label,16));
        android.widget.TextView value=SpotifyStyle.text(screen,"Unavailable",15,SpotifyStyle.SUBDUED,SpotifyStyle.Font.REGULAR);if("value".equals(row.type))value.setTextIsSelectable(true);box.addView(value);
        android.widget.ProgressBar bar=new android.widget.ProgressBar(screen,null,android.R.attr.progressBarStyleHorizontal);
        if("progress".equals(row.type)){
            bar.setMax(row.max);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(SpotifyStyle.accent()));
            box.addView(bar,new LinearLayout.LayoutParams(-1,AddonUi.dp(screen,12)));
        }
        parent.addView(box,new LinearLayout.LayoutParams(-1,-2));
        bindVisible(box,()->{
            try{
                String text=store.pageValues(entry).optString(row.key,"");
                if("progress".equals(row.type)){
                    int n=-1;try{n=Integer.parseInt(text);}catch(NumberFormatException ignored){}
                    boolean valid=n>=0&&n<=row.max;bar.setProgress(valid?n:0);value.setText(valid?n+" / "+row.max:"Unavailable");
                }else value.setText(text.isEmpty()?"Unavailable":text.substring(0,Math.min(240,text.length())));
            }catch(Exception e){value.setText("Unavailable");bar.setProgress(0);}
        });
    }

    /** No background polling: refresh bound native rows only while attached to a visible page. */
    private static void bindVisible(View view,Runnable refresh){
        Handler handler=new Handler(Looper.getMainLooper());
        Runnable pulse=new Runnable(){public void run(){
            if(!view.isAttachedToWindow())return;
            if(view.isShown())refresh.run();
            handler.postDelayed(this,2000);
        }};
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){handler.removeCallbacks(pulse);handler.post(pulse);}
            public void onViewDetachedFromWindow(View v){handler.removeCallbacks(pulse);}
        });
        if(view.isAttachedToWindow())handler.post(pulse);
    }

    private static void editSetting(SpicetifySettingsScreen screen,AddonSetting setting,Object value,java.util.function.Consumer<Object> save){
        if("select".equals(setting.type)){
            new AlertDialog.Builder(screen).setTitle(setting.label)
                    .setSingleChoiceItems(setting.options.toArray(new String[0]),setting.options.indexOf(value),(d,w)->{
                        d.dismiss();save.accept(setting.options.get(w));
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
                    .setPositiveButton("Save",(d,w)->save.accept(slider.getProgress()+setting.min)).show();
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
                    .setPositiveButton("Save",(d,w)->save.accept(preview.getText().toString())).show();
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
                        save.accept(next);
                    }catch(NumberFormatException e){Toast.makeText(screen,"Invalid number",Toast.LENGTH_SHORT).show();}
                }).show();
    }

    private static void navigation(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,String selected){
        String[] tabs={"Installed","Browse","Settings"};
        AddonUi.tabs(content,tabs,selected,index->{
            switch(index){
                case 1:marketplace(screen,content,store);break;
                case 2:loaderSettings(screen,content,store);break;
                default:build(screen,content);
            }
        });
    }

    private static void page(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,String title){
        String selected; String description;
        switch(title){
            case "Marketplace": case "Browse add-ons": case "Updates": case "Catalog sources": case "Review package":
            case "Developer profile":
                selected="Browse";description="Discover packages and review updates on your terms.";break;
            case "Loader settings": case "Backup & recovery": case "Developer tools":
            case "Android sandbox preview": case "Live console": case "Import setup":
                selected="Settings";description="Choose how the loader behaves on this device.";break;
            case "Installed":
                selected="Installed";description="";break;
            default: selected="Installed";description="";break;
        }
        page(screen,content,store,title,selected,description);
    }

    private static void page(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,String title,String selected,String description){
        if ("Installed".equals(title) || "Marketplace".equals(title) || "Loader settings".equals(title)) {
            screen.setPageBack(null);
        } else if ("Browse".equals(selected)) {
            screen.setPageBack(()->marketplace(screen,content,store));
        } else if ("Settings".equals(selected)) {
            screen.setPageBack(()->loaderSettings(screen,content,store));
        } else {
            screen.setPageBack(()->build(screen,content));
        }
        content.removeAllViews();
        int inset=AddonUi.dp(screen,16);content.setPadding(inset,AddonUi.dp(screen,8),inset,AddonUi.dp(screen,16));
        if(content.getParent() instanceof android.widget.ScrollView)((android.widget.ScrollView)content.getParent()).scrollTo(0,0);
        navigation(screen,content,store,selected);
        AddonUi.heading(content,title,description);
    }

    private static void marketplace(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        page(screen,content,store,"Marketplace");
        LinearLayout library=AddonUi.card(content);
        AddonUi.actionRow(library,"Manual updates","Check selected packages and review before installing",v->updates(screen,content,store));
        AddonUi.actionRow(library,"Install from GitHub","Review a commit-pinned package",v->install(screen,content,store));
        CatalogCache cache=new CatalogCache(screen);
        AddonUi.label(content,"Catalogs");
        for(String source:new CatalogPreferences(screen).sources()){
            LinearLayout card=AddonUi.card(content);
            boolean official=source.equals(AddonCatalog.OFFICIAL);
            AddonUi.infoRow(card,official?"Official marketplace":AddonSource.publisher(source),official?"Curated add-ons from the loader project":"Custom GitHub catalog");
            String title=official?"Official marketplace":AddonSource.publisher(source)+" ("+AddonSource.path(source)+")";
            CatalogCache.Cached cached=cache.get(source);
            catalogActions(card,title,cached==null?null:"Saved "+new java.util.Date(cached.savedAt)+" · may be outdated",
                    v->browse(screen,content,store,source),v->showCachedCatalog(screen,content,store,cached));
        }
        LinearLayout more=AddonUi.disclosure(content,"Marketplace preferences","Sources and browsing data");
        AddonUi.actionRow(more,"Manage sources","Add or remove catalog repositories",v->sources(screen,content,store));
        AddonUi.actionRow(more,"Clear saved catalogs","Delete cached marketplace metadata",v->new AlertDialog.Builder(screen).setTitle("Clear saved catalogs?").setMessage("Installed add-ons and favorites remain unchanged.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{cache.clear();marketplace(screen,content,store);}).show());
        AddonUi.actionRow(more,"Clear browsing history","Remove local recently viewed add-ons",v->new AlertDialog.Builder(screen).setTitle("Clear browsing history?").setMessage("Favorites and installed add-ons remain unchanged.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{
            try{new MarketplacePreferences(screen).clearRecent();marketplace(screen,content,store);}catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
        }).show());
        AddonUi.actionRow(more,"Clear local favorites","Remove saved marketplace shortcuts",v->new AlertDialog.Builder(screen).setTitle("Clear favorites?").setMessage("Installed add-ons will not change.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{
            try{new MarketplacePreferences(screen).clear();marketplace(screen,content,store);}catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
        }).show());
    }

    static void catalogActions(LinearLayout card,String sourceTitle,String savedSummary,
                               View.OnClickListener browse,View.OnClickListener saved){
        AddonUi.primary(card,"Browse catalog",browse).setContentDescription("Browse catalog: "+sourceTitle);
        if(savedSummary!=null)AddonUi.actionRow(card,"Browse saved catalog",savedSummary,saved)
                .setContentDescription("Browse saved catalog: "+sourceTitle+". "+savedSummary);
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
                    .setMessage("Only add repositories you trust. Catalog hashes check file consistency, not publisher identity.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Add",(d,w)->{
                        try { prefs.add(input.getText().toString().trim()); sources(screen,content,store); }
                        catch(Exception e){ Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show(); }
                    }).show();
        });
        for(String source:prefs.sources()) {
            if(source.equals(AddonCatalog.OFFICIAL)) continue;
            LinearLayout card=AddonUi.card(content);
            AddonUi.infoRow(card,AddonSource.publisher(source),"Custom catalog");
            AddonUi.actionRow(card,"Remove source",source,v->new AlertDialog.Builder(screen).setTitle("Remove catalog?")
                    .setMessage("Installed add-ons are kept.").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{
                        try{prefs.remove(source);new CatalogCache(screen).remove(source);sources(screen,content,store);}catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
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
                String raw=AddonSource.download(pinned);
                AddonCatalog catalog=AddonCatalog.parse(pinned,raw);
                try{new CatalogCache(screen).save(source,pinned,raw);}catch(Exception e){android.util.Log.w("SpotifyAndroid","Catalog cache not saved",e);}
                new Handler(Looper.getMainLooper()).post(()->{
                    if(content.isAttachedToWindow() && content.getChildAt(0)==marker)showCatalog(screen,content,store,catalog);
                });
            }catch(Exception error){
                new Handler(Looper.getMainLooper()).post(()->{
                    if(content.isAttachedToWindow() && content.getChildAt(0)==marker){
                        page(screen,content,store,"Browse add-ons");
                        AddonUi.empty(content,"Unable to load catalog",String.valueOf(error.getMessage()));
                        AddonUi.primary(content,"Try again",v->browse(screen,content,store,source));
                        CatalogCache.Cached cached=new CatalogCache(screen).get(source);
                        if(cached!=null)AddonUi.actionRow(content,"Browse saved catalog","May be outdated; saved "+new java.util.Date(cached.savedAt),v->showCachedCatalog(screen,content,store,cached));
                    }
                });
            }finally{DOWNLOADING.set(false);}
        },"SpotifyAndroid catalog").start();
    }

    private static void showCachedCatalog(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,CatalogCache.Cached cached){
        showCatalog(screen,content,store,cached.catalog,true);
    }
    private static void showCatalog(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonCatalog catalog){showCatalog(screen,content,store,catalog,false);}
    private static void showCatalog(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonCatalog catalog,boolean cached){
        page(screen,content,store,"Browse add-ons");
        AddonUi.infoRow(content,catalog.name,catalog.items.size()+" available");
        if(cached)AddonUi.infoRow(content,"Saved catalog","Offline metadata only. Refresh online before installing or updating.");
        EditText search=new EditText(screen);search.setSingleLine(true);search.setHint("Search names, categories, developers");SpotifyStyle.style(search);
        content.addView(search,new LinearLayout.LayoutParams(-1,-2));AddonUi.space(content,10);
        java.util.TreeSet<String> categories=new java.util.TreeSet<>();
        for(AddonCatalog.Item item:catalog.items)categories.add(item.category);
        String[] categoryOptions=new String[categories.size()+1];categoryOptions[0]="All categories";int index=1;
        for(String category:categories)categoryOptions[index++]=category;
        String[] statusOptions={"All packages","Not installed","Installed","Updates available","Source conflicts","Compatible","Incompatible","Favorites","Recently viewed"};
        MarketplacePreferences favorites=new MarketplacePreferences(screen);
        String[] sortOptions={"Catalog order","Name A–Z","Name Z–A","Favorites first","Recently viewed first"};
        int[] selections={0,0,0};
        LinearLayout filters=AddonUi.card(content);
        android.widget.TextView filterSummary=AddonUi.body(screen,"All categories · All packages · Catalog order");
        filters.addView(filterSummary);
        LinearLayout results=SpotifyStyle.column(screen);
        Runnable refresh=()->{
            filterSummary.setText(categoryOptions[selections[0]]+" · "+statusOptions[selections[1]]+" · "+sortOptions[selections[2]]);
            results.removeAllViews();String query=search.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            java.util.List<AddonCatalog.Item> items=new java.util.ArrayList<>(catalog.items);
            if(selections[2]!=0){
                java.util.Comparator<AddonCatalog.Item> order=java.util.Comparator.comparing(item->item.name.toLowerCase(java.util.Locale.ROOT));
                if(selections[2]==4)items.sort(java.util.Comparator.<AddonCatalog.Item>comparingInt(item->{int rank=favorites.recentRank(item);return rank<0?Integer.MAX_VALUE:rank;}).thenComparing(order));
                else if(selections[2]==3)items.sort(java.util.Comparator.<AddonCatalog.Item,Boolean>comparing(favorites::favorite).reversed().thenComparing(order));
                else items.sort(selections[2]==1?order:order.reversed());
            }
            java.util.Map<String,AddonStore.Entry> installed=new java.util.HashMap<>();
            for(AddonStore.Entry entry:store.list())installed.put(entry.addon.id,entry);
            int count=0;
            for(AddonCatalog.Item item:items){
                if(!(item.name+" "+item.description+" "+item.id+" "+item.category+" "+item.developer).toLowerCase(java.util.Locale.ROOT).contains(query))continue;
                if(selections[0]!=0&&!item.category.equals(categoryOptions[selections[0]]))continue;
                AddonStore.Entry old=installed.get(item.id);
                boolean conflict=old!=null&&(!AddonSource.publisher(old.source).equals(AddonSource.publisher(item.url))||!AddonSource.path(old.source).equals(AddonSource.path(item.url)));
                boolean update=old!=null&&!conflict&&item.version>old.addon.version;
                int state=old==null?1:conflict?4:update?3:2;
                String problem=compatibilityProblem(screen,item);
                if(selections[1]==5 && (item.compatibility==null||problem!=null))continue;
                if(selections[1]==6 && problem==null)continue;
                if(selections[1]==7&&!favorites.favorite(item))continue;
                if(selections[1]==8&&favorites.recentRank(item)<0)continue;
                if(selections[1]>0&&selections[1]<5&&selections[1]!=state&&!(selections[1]==2&&state==3))continue;
                count++;LinearLayout card=AddonUi.card(results);
                LinearLayout chips=AddonUi.line(screen);AddonUi.chip(chips,item.category,false);
                if(state!=1)AddonUi.chip(chips,conflict?"Source conflict":update?"Update available":"Installed",update);
                card.addView(chips);
                AddonUi.infoRow(card,item.name,item.description);
                if(favorites.favorite(item))AddonUi.infoRow(card,"Saved","In your local favorites");
                if(favorites.recentRank(item)>=0)AddonUi.chip(chips,"Viewed",false);
                if(item.compatibility!=null)AddonUi.infoRow(card,"Compatibility",problem==null?"Declared compatible · API "+item.compatibility.api:problem);
                AddonUi.actionRow(card,"View details","v"+item.version+" · "+item.developer,v->catalogDetails(screen,content,store,catalog,item,cached));
            }
            if(count==0)AddonUi.empty(results,catalog.items.isEmpty()?"No add-ons available yet":"No matching add-ons",catalog.items.isEmpty()?"Production add-ons will appear here.":"Try different filters or another search.");
        };
        String[][] choices={categoryOptions,statusOptions,sortOptions};
        String[] labels={"Category","Status","Sort"};
        for(int i=0;i<labels.length;i++){
            final int n=i;
            AddonUi.actionRow(filters,labels[i],"Choose "+labels[i].toLowerCase(java.util.Locale.ROOT),v->
                new AlertDialog.Builder(screen).setTitle(labels[n]).setSingleChoiceItems(choices[n],selections[n],(d,w)->{
                    selections[n]=w;d.dismiss();refresh.run();
                }).setNegativeButton("Cancel",null).show());
        }
        AddonUi.actionRow(filters,"Reset filters","Show all packages",v->{java.util.Arrays.fill(selections,0);search.setText("");refresh.run();});
        content.addView(results,new LinearLayout.LayoutParams(-1,-2));
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence t,int start,int count,int after){}
            public void onTextChanged(CharSequence t,int start,int before,int count){refresh.run();}
            public void afterTextChanged(android.text.Editable t){}
        });
        refresh.run();
    }

    private static String compatibilityProblem(SpicetifySettingsScreen screen,AddonCatalog.Item item){
        if(item.compatibility==null)return null;
        String version="";
        try{version=screen.getPackageManager().getPackageInfo(screen.getPackageName(),0).versionName;}catch(Exception ignored){}
        return item.compatibility.problem(android.os.Build.VERSION.SDK_INT,version);
    }
    private static void catalogDetails(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store, AddonCatalog catalog, AddonCatalog.Item item,boolean cached) {
        AddonStore.Entry installed=null;
        for(AddonStore.Entry entry:store.list()) if(entry.addon.id.equals(item.id)) installed=entry;
        final AddonStore.Entry expected=installed;
        boolean eligible=installed==null || (item.version>installed.addon.version &&
                AddonSource.publisher(item.url).equals(AddonSource.publisher(installed.source)) && AddonSource.path(item.url).equals(AddonSource.path(installed.source)));
        page(screen,content,store,item.name,"Browse","");
        LinearLayout details=AddonUi.card(content);
        AddonUi.infoRow(details,item.name,item.description);
        AddonUi.infoRow(details,"Developer",item.developer+" · "+AddonSource.publisher(item.url));
        AddonUi.actionRow(details,"Developer profile","Repository and other packages",v->developerProfile(screen,content,store,catalog,item,cached));
        MarketplacePreferences favorites=new MarketplacePreferences(screen);
        try{favorites.viewed(item);}catch(RuntimeException e){android.util.Log.w("SpotifyAndroid","Unable to record local browsing history");}
        boolean saved=favorites.favorite(item);
        AddonUi.actionRow(details,saved?"Remove from favorites":"Save to favorites","Only stored on this device",v->{
            try{favorites.setFavorite(item,!saved);catalogDetails(screen,content,store,catalog,item,cached);}
            catch(Exception e){Toast.makeText(screen,e.getMessage(),Toast.LENGTH_LONG).show();}
        });
        AddonUi.infoRow(details,"Category",item.category);
        if("almogmaman12/spotifyandroid-loader".equals(AddonSource.publisher(item.url)))AddonUi.actionRow(details,"Give feedback","Open the public GitHub feedback form in your browser",v->{
            new AlertDialog.Builder(screen).setTitle("Public add-on feedback").setMessage("Share your actual experience with "+item.id+" v"+item.version+". GitHub issues are public. Do not include account details or private logs. Nothing is submitted by the loader.").setNegativeButton("Cancel",null).setPositiveButton("Open GitHub",(d,w)->{
                try{
                    android.net.Uri url=android.net.Uri.parse("https://github.com/almogmaman12/SpotifyAndroid-Loader/issues/new").buildUpon().appendQueryParameter("template","addon_feedback.yml").appendQueryParameter("title","[Add-on feedback]: "+item.id+" v"+item.version).appendQueryParameter("package",item.id+" v"+item.version).build();
                    screen.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,url));
                }catch(Exception e){Toast.makeText(screen,"No browser available",Toast.LENGTH_SHORT).show();}
            }).show();
        });
        AddonUi.infoRow(details,"Version "+item.version,item.changelog);
        if(installed!=null)AddonUi.infoRow(details,"Installed version","v"+installed.addon.version);
        String problem=compatibilityProblem(screen,item);
        AddonUi.infoRow(details,"Compatibility",item.compatibility==null?"Not declared by developer":problem==null?"Declared compatible · API "+item.compatibility.api+" · Android SDK "+item.compatibility.minAndroid+"+":problem);
        if(item.compatibility!=null)AddonUi.infoRow(details,"Spotify versions",item.compatibility.spotifyVersions.isEmpty()?"Not restricted by catalog":android.text.TextUtils.join(", ",item.compatibility.spotifyVersions));
        if(!cached&&!item.media.isEmpty()){
            AddonUi.label(content,"Images");
            LinearLayout gallery=AddonUi.card(content);
            for(AddonCatalog.Media media:item.media)AddonUi.actionRow(gallery,"icon".equals(media.kind)?"View icon":"View screenshot",media.alt,v->showCatalogImage(screen,content,media));
        }
        if(!item.history.isEmpty()){
            AddonUi.label(content,"Version history");
            LinearLayout history=AddonUi.card(content);
            for(AddonCatalog.Release release:item.history){if(cached)AddonUi.infoRow(history,"v"+release.version,release.changelog);else AddonUi.actionRow(history,"v"+release.version,release.changelog,v->reviewHistorical(screen,content,store,item,release,expected));}
        }
        if(cached)AddonUi.infoRow(details,"Saved catalog","Online refresh is required before package review.");
        if(!cached&&eligible&&problem==null)AddonUi.primary(content,installed==null?"Review install":"Review update",v->download(screen,content,store,item.url,expected,item));
        AddonUi.actionRow(content,"Back to catalog","Return to package list",v->showCatalog(screen,content,store,catalog,cached));
    }
    private static void developerProfile(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonCatalog catalog,AddonCatalog.Item item,boolean cached){
        String repo=AddonSource.publisher(item.url);
        page(screen,content,store,"Developer profile");
        LinearLayout profile=AddonUi.card(content);
        AddonUi.infoRow(profile,item.developer,"Catalog-declared name, not a verified publisher identity.");
        AddonUi.infoRow(profile,"GitHub repository",repo);
        AddonUi.actionRow(profile,"Open repository","github.com/"+repo,v->{
            try{screen.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/"+repo)));}
            catch(Exception e){Toast.makeText(screen,"No browser available",Toast.LENGTH_SHORT).show();}
        });
        AddonUi.label(content,"Packages from this repository");
        for(AddonCatalog.Item other:catalog.items)if(repo.equals(AddonSource.publisher(other.url))){
            LinearLayout row=AddonUi.card(content);
            AddonUi.infoRow(row,other.name,"v"+other.version+" · "+other.category+" · "+other.developer);
            AddonUi.actionRow(row,"View package",other.description,v->catalogDetails(screen,content,store,catalog,other,cached));
        }
        AddonUi.actionRow(content,"Back to package",item.name,v->catalogDetails(screen,content,store,catalog,item,cached));
    }

    private static void showCatalogImage(SpicetifySettingsScreen screen,LinearLayout content,AddonCatalog.Media media){
        if(!DOWNLOADING.compareAndSet(false,true)){Toast.makeText(screen,"Another request is running",Toast.LENGTH_SHORT).show();return;}
        View marker=content.getChildAt(0);
        new Thread(()->{
            try{
                android.graphics.Bitmap bitmap=app.spicetify.extension.spotify.addons.CatalogImages.load(media);
                new Handler(Looper.getMainLooper()).post(()->{
                    if(!content.isAttachedToWindow()||content.getChildAt(0)!=marker)return;
                    android.widget.ImageView image=new android.widget.ImageView(screen);image.setImageBitmap(bitmap);
                    image.setAdjustViewBounds(true);image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);image.setContentDescription(media.alt);
                    android.widget.ScrollView scroll=new android.widget.ScrollView(screen);scroll.addView(image);
                    new AlertDialog.Builder(screen).setTitle(media.alt).setView(scroll).setPositiveButton("Close",null).show();
                });
            }catch(Exception error){new Handler(Looper.getMainLooper()).post(()->Toast.makeText(screen,"Image unavailable: "+error.getMessage(),Toast.LENGTH_LONG).show());}
            finally{DOWNLOADING.set(false);}
        },"SpotifyAndroid catalog image").start();
    }
    private static void reviewHistorical(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,AddonCatalog.Item item,AddonCatalog.Release release,AddonStore.Entry expected){
        if(!DOWNLOADING.compareAndSet(false,true)){Toast.makeText(screen,"Another request is running",Toast.LENGTH_SHORT).show();return;}
        View marker=content.getChildAt(0);
        new Thread(()->{
            try{
                String raw=AddonSource.download(release.url);
                AddonPackage old=release.verify(raw,item.id);
                String problem=old.script==null?null:SandboxAvailability.problem();
                boolean eligible=problem==null&&(expected==null||release.version<expected.addon.version&&
                    AddonSource.publisher(expected.source).equals(AddonSource.publisher(release.url))&&
                    AddonSource.path(expected.source).equals(AddonSource.path(release.url)));
                new Handler(Looper.getMainLooper()).post(()->{
                    if(!content.isAttachedToWindow()||content.getChildAt(0)!=marker)return;
                    android.widget.ScrollView scroll=new android.widget.ScrollView(screen);
                    LinearLayout review=SpotifyStyle.column(screen);
                    review.setPadding(AddonUi.dp(screen,16),AddonUi.dp(screen,8),AddonUi.dp(screen,16),AddonUi.dp(screen,8));
                    AddonUi.infoRow(review,"Historical release","v"+release.version+" · API "+old.api+" · "+old.runtime);
                    AddonUi.infoRow(review,"Compatibility","Current catalog compatibility describes its latest release, not necessarily this older version.");
                    AddonUi.infoRow(review,"Repository",AddonSource.publisher(release.url));
                    AddonUi.infoRow(review,"Source",release.url);
                    AddonUi.infoRow(review,"SHA-256",release.hash);
                    AddonUi.infoRow(review,"Permissions",permissions(old));
                    showDependencies(review,old,release.url);
                    AddonUi.infoRow(review,"Changelog",release.changelog);
                    if(expected!=null)AddonUi.infoRow(review,"Currently installed","v"+expected.addon.version);
                    if(problem!=null)AddonUi.infoRow(review,"Unavailable",problem);
                    if(!eligible&&problem==null)AddonUi.infoRow(review,"Read-only","Same version, newer version or different source; use normal update review for newer versions.");
                    android.widget.TextView text=AddonUi.body(screen,old.script==null?old.json():old.script);text.setTextIsSelectable(true);review.addView(text);
                    scroll.addView(review);
                    AlertDialog.Builder dialog=new AlertDialog.Builder(screen).setTitle(item.name+" v"+release.version).setView(scroll).setNegativeButton("Close",null);
                    if(eligible)dialog.setPositiveButton(expected==null?"Review install":"Review downgrade",(d,w)->
                        new AlertDialog.Builder(screen).setTitle(expected==null?"Install older version?":"Switch to older version?")
                        .setMessage("Older releases may lack fixes or be incompatible with this device. The package installs disabled. "+(expected==null?"":"The current installation and its data replace the existing recovery copy. The older version starts with default settings and empty storage. ")+"Review and enable separately.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Install disabled",(d2,w2)->
                            change(screen,content,()->store.installHistoricalReviewed(expected,item,release,raw))).show());
                    dialog.show();
                });
            }catch(Exception error){new Handler(Looper.getMainLooper()).post(()->Toast.makeText(screen,"History unavailable: "+error.getMessage(),Toast.LENGTH_LONG).show());}
            finally{DOWNLOADING.set(false);}
        },"SpotifyAndroid release history").start();
    }

    private static void updates(SpicetifySettingsScreen screen, LinearLayout content, AddonStore store) {
        page(screen,content,store,"Updates");
        UpdateCenter center=new UpdateCenter(screen);
        LinearLayout settings=AddonUi.card(content);
        AddonUi.infoRow(settings,"Manual updates only","Check for updates when you choose. No background scans or automatic installations.");
        AddonUi.infoRow(settings,"Last scan",center.lastScan()==0?"Not checked yet":new java.util.Date(center.lastScan()).toString());
        View marker=content.getChildAt(0);
        AddonUi.primary(settings,center.busy()?"Scan in progress":"Check all updates",v->{
            boolean started=center.request(()->new Handler(Looper.getMainLooper()).post(()->{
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
            case "library.read":return "Read a bounded snapshot of saved playlists, albums and (API 6) artists.";
            case "library.tracks":return "Read up to 512 playable Liked Songs.";
            case "volume.read":return "Read this Android device’s media volume.";
            case "native.queue":return "Read a bounded Spotify core queue snapshot only on explicit custom-page actions; no editing.";
            case "native.options.write":return "Request shuffle or repeat changes during an explicit custom-page action on local playback; Spotify can refuse.";
            case "ui.slots":return "Offer a reviewed appearance for supported native UI slots. Requires separate explicit selection on a compatible screen; never changes an unsupported screen.";
            case "lyrics.read":return "Read a current line from Spotify’s recently observed uncapped line-synced lyrics UI on explicit page actions. Requires local matching playback; no independent retrieval.";
            case "playlist.create":return "Request creating one empty playlist in your current Spotify account, with separate native name confirmation. Uses Spotify visibility defaults.";
            case "playlist.edit":return "Request removing or moving a reviewed owned playlist row (before another reviewed row in API 20). Fresh content/row checks and native confirmation required; Spotify can refuse.";
            case "native.pages.read":return "Read a fresh bounded page of an explicitly declared playlist or library source on a custom-page action, including offsets beyond cached scans.";
            case "network.get":return "Fetch explicitly declared public HTTPS resources after confirmation of each page action; no arbitrary URLs or credentials.";
            case "playlist.add":return "Request adding one track to your currently playing, owned, editable playlist after an explicit custom-page action. Spotify can refuse.";
            case "native.queue.edit":return "Request removing or moving one reviewed upcoming track with a matching fresh queue revision; requires native.queue and explicit local page actions.";
            case "native.queue.add":return "Request adding one track to the local queue during an explicit custom-page action; Spotify can refuse.";
            case "events.nativeState":return "Observe best-effort native playback option changes on the same track; no polling or write access.";
            case "native.state":return "Read the observed Spotify core playback position, duration and playback options; missing values remain unknown.";
            case "ui.actions":return "Offer declared user-tapped actions on supported Spotify surfaces. No automatic native commands.";
            case "ui.theme":return "Offer static color palettes for explicit user selection; cannot change themes from JavaScript.";
            case "events.playback":return "Receive best-effort playback-state or published queue changes from the matching Android media session.";
            case "timeline.read":return "Read playback timeline from the matching Android media session.";
            case "queue.read":return "Read the matching Android media session queue, when provided.";
            case "player.transport":return "Request pause, resume, previous or seek after a user taps an add-on action.";
            case "ui.pages":return "Render local dynamic pages and handle explicitly tapped actions.";
            case "volume.write":return "Change this Android device’s media volume.";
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
        String result=android.text.TextUtils.join(", ", scopes);
        for(app.spicetify.extension.spotify.addons.UiSlotContribution slot:addon.uiSlots)result+="\nUI slot (requires separate opt-in): "+slot.slot+" / "+slot.title;
        for(app.spicetify.extension.spotify.addons.NetworkResource resource:addon.resources)result+="\nResource · "+resource.action+": "+resource.url;
        return result;
    }

    private interface Change { void run() throws Exception; }

    private static void change(SpicetifySettingsScreen screen, LinearLayout content, Change action) {
        change(screen,()->build(screen,content),action);
    }

    private static void change(SpicetifySettingsScreen screen,Runnable render,Change action){
        try { action.run(); AddonRuntime.reload(screen); }
        catch (Exception error) { Toast.makeText(screen, error.getMessage(), Toast.LENGTH_LONG).show(); }
        render.run();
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
        download(screen,content,store,source,expected,catalogItem,null);
    }
    private static void download(SpicetifySettingsScreen screen,LinearLayout content,AddonStore store,
                                 String source,AddonStore.Entry expected,AddonCatalog.Item catalogItem,SetupTransfer.Item setup) {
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
                if(addon.script!=null){String problem=SandboxAvailability.problem();if(problem!=null)throw new IllegalStateException(problem);}
                org.json.JSONObject imported=setup==null?null:setup.verify(addon,pinned);
                if (expected != null && !expected.addon.id.equals(addon.id))
                    throw new IllegalArgumentException("Update ID mismatch");
                AddonStore.Entry reviewEntry=expected;
                if(reviewEntry==null)for(AddonStore.Entry installed:store.list())if(installed.addon.id.equals(addon.id))reviewEntry=installed;
                final AddonStore.Entry reviewed=reviewEntry;
                if(setup!=null&&reviewed!=null)throw new IllegalArgumentException("Already installed; setup cannot replace it");
                if(reviewed!=null && (!AddonSource.publisher(reviewed.source).equals(AddonSource.publisher(pinned))||!AddonSource.path(reviewed.source).equals(AddonSource.path(pinned))))throw new SecurityException("Update source changed; uninstall first");
                String hash = AddonSource.fingerprint(raw);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (!content.isAttachedToWindow() || content.getChildAt(0)!=marker) return;
                    if (reviewed != null && addon.version <= reviewed.addon.version) {
                        Toast.makeText(screen, "No newer compatible version", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    page(screen,content,store,"Review package");
                    LinearLayout summary=AddonUi.card(content);
                    AddonUi.infoRow(summary,addon.name,"Version "+addon.version+" · "+addon.runtime);
                    AddonUi.infoRow(summary,"Publisher",AddonSource.publisher(pinned));
                    AddonUi.infoRow(summary,"Package ID",addon.id);
                    AddonUi.infoRow(summary,"Source path",AddonSource.path(pinned));
                    if(reviewed!=null)AddonUi.infoRow(summary,"Update","v"+reviewed.addon.version+" → v"+addon.version);
                    AddonUi.infoRow(summary,"Review required","Only install code from repositories you trust.");
                    showDependencies(summary,addon,pinned);
                    for(app.spicetify.extension.spotify.addons.AddonAction action:addon.actions)AddonUi.infoRow(summary,"Native action · "+action.surface,action.label);
                    for(app.spicetify.extension.spotify.addons.AddonTheme theme:addon.themes)AddonUi.infoRow(summary,"Theme palette",theme.name+" · explicit personal-theme import only");
                    AddonUi.label(content,"Permissions");
                    LinearLayout scopes=AddonUi.card(content);
                    for(String scope:new java.util.TreeSet<>(addon.permissions))
                        AddonUi.infoRow(scopes,scope,(reviewed!=null&&!reviewed.addon.permissions.contains(scope)?"NEW PERMISSION · ":"")+permissionDescription(scope));
                    for(app.spicetify.extension.spotify.addons.NativePageRead read:addon.pageReads)AddonUi.infoRow(scopes,"Native page · "+read.action,read.source+" · offset setting "+read.offsetKey+" · limit "+read.limit);
                    for(app.spicetify.extension.spotify.addons.UiSlotContribution slot:addon.uiSlots)AddonUi.infoRow(scopes,"Native UI slot: "+slot.slot,slot.title+" ("+slot.mode.name().toLowerCase(java.util.Locale.ROOT)+"; active only when enabled)");
                    for(app.spicetify.extension.spotify.addons.NetworkResource resource:addon.resources)AddonUi.infoRow(scopes,"HTTPS resource · "+resource.action,resource.url);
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
                    if(imported!=null){
                        AddonUi.label(content,"Imported settings");
                        LinearLayout importedCard=AddonUi.card(content);
                        for(AddonSetting setting:addon.settings)if(imported.has(setting.key))AddonUi.infoRow(importedCard,setting.label,String.valueOf(imported.opt(setting.key)));
                        AddonUi.infoRow(importedCard,"Setup","Only these reviewed settings will be applied. No local storage is imported.");
                    }
                    AddonUi.infoRow(details,"Activation","The package installs disabled. Enable it separately after reviewing its permissions.");
                    AddonUi.primary(content,reviewed==null?"Install add-on":"Install update",v->{
                        new AlertDialog.Builder(screen).setTitle("Confirm installation")
                            .setMessage("Install "+addon.name+" v"+addon.version+" disabled?")
                            .setNegativeButton("Cancel",null).setPositiveButton("Install",(d,w)->
                                change(screen,content,()->{if(setup==null)store.installReviewed(reviewed,addon,pinned);else store.installSetupReviewed(setup,addon,pinned);})).show();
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
