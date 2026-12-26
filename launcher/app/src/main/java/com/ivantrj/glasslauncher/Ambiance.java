package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.PowerManager;
import android.view.View;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;

/**
 * What the stage stands on and its menu (Ambiance): the real light of the hour, the
 * household's photos or plain black, adding and sorting photos from a phone, and resting.
 * The choice is remembered.
 */
final class Ambiance {

    interface Host {
        /** One of HomeScene.LIGHT, PHOTO, BLACK. */
        void onBackground(int mode);
        void writeNote();
        void eraseNote();
        boolean hasNote();
        void showFamily(List<FamilyMembers.Member> members);
        void onNote(FamilyNote note);
        void announce(String text);
        void cheer();
        void showPanel(Panel.Content content);
        void closePanel();
        void onCities();
        void onSeason();
        void openFamily();
        void onOptions();
        int hiddenApps();
        void showHiddenApps();
    }

    /** Without a key for this long, the photos let the TV go to its screensaver and sleep. */
    private static final long AWAKE_MS = 2 * 60 * 60_000L;

    static final String SKY = "sky", PHOTOS = "photos", BLACK = "black";
    /** Which photos the slideshow shows. */
    private static final String PHONE = "phone", ALBUM = "album", ALL = "all", THEME = "theme";

    private final Context context;
    private final Wallpaper wallpaper;
    private final View photoLayer;
    private final PhotoBackground photos;
    private final PhotoStore store;
    private final SharedAlbum album;
    private final RelayLink relay;
    private final FamilyMenu people;
    private final ThemePhotos theme;
    private final ThemeMenu themes;
    private final ExecutorService io;
    private final SideMenu menu;
    private final CalmMode calm;
    private final SharedPreferences prefs;
    private final Host host;
    private final Handler main;
    private final Updates updates;
    private boolean started;
    private final Runnable letSleep;

    Ambiance(Wallpaper wallpaper, View photoLayer, PhotoBackground photos, PhotoStore store, SharedAlbum album,
             SideMenu menu, CalmMode calm, SharedPreferences prefs, ExecutorService io, Handler main, Host host) {
        this.wallpaper = wallpaper;
        context = photoLayer.getContext();
        this.photoLayer = photoLayer;
        this.photos = photos;
        this.store = store;
        this.album = album;
        this.io = io;
        this.menu = menu;
        this.calm = calm;
        this.prefs = prefs;
        this.main = main;
        this.host = host;
        relay = new RelayLink(context.getFilesDir(), prefs, main, new RelayLink.Listener() {
            @Override public void onFarNote(FamilyNote note) { host.onNote(note); }
            @Override public void onWaveSeen(String news) { host.announce(news); }
        });
        photos.every(prefs.getInt("photo_seconds", 60));
        theme = new ThemePhotos(context.getFilesDir(), main, this::onThemePhotos);
        themes = new ThemeMenu(context, menu, theme, main, new ThemeMenu.Host() {
            @Override public void announce(String text) { host.announce(text); }
            @Override public void showPanel(Panel.Content content) { host.showPanel(content); }
            @Override public void closePanel() { host.closePanel(); }
            @Override public void showTheme() { showPhotosFrom(THEME); }
        });
        people = new FamilyMenu(context, menu, relay, new FamilyMenu.Host() {
            @Override public void announce(String text) { host.announce(text); }
            @Override public void cheer() { host.cheer(); }
        });
        updates = new Updates(context, prefs, io, main);
        letSleep = () -> photoLayer.setKeepScreenOn(false);
    }

    private String mode() { return prefs.getString("ambiance", SKY); }

    void start() {
        started = true;
        applyMode();
        album.syncIfStale();
        relay.start();
        theme.resume();
        updates.askIfStale(v -> host.announce("Version " + v + " disponible : ouvrez Ambiance"));
        onKey();
    }

    void stop() {
        started = false;
        photos.stop();
        album.stop();
        relay.stop(!context.getSystemService(PowerManager.class).isInteractive());
        theme.stop();
        main.removeCallbacks(letSleep);
    }

    /**
     * Holds off Amazon's screensaver, which would cover the photos after a few minutes.
     * It only counts while the photo layer is visible: other backgrounds sleep as usual.
     */
    void onKey() {
        photoLayer.setKeepScreenOn(true);
        main.removeCallbacks(letSleep);
        main.postDelayed(letSleep, AWAKE_MS);
    }

    void onMinute() {
        album.syncIfStale();
        relay.onMinute();
        if (started) theme.resume();
    }

    private String source() {
        String from = prefs.getString("photos_from", ALL);
        return album.configured() || THEME.equals(from) ? from : ALL;
    }

    String credit(File photo) { return photo == null || !THEME.equals(source()) ? "" : theme.credit(photo); }

    private void onThemePhotos(boolean first) {
        if (!THEME.equals(source()) || !PHOTOS.equals(mode())) return;
        if (first) applyMode(); // the former theme is gone
        else if (photos.running()) photos.reload();
    }

    private PhotoStore[] stores() {
        switch (source()) {
            case PHONE: return new PhotoStore[] {store};
            case ALBUM: return new PhotoStore[] {album.store()};
            case THEME: return new PhotoStore[] {theme.store()};
            default: return new PhotoStore[] {store, album.store()};
        }
    }

    private int photoCount() {
        int n = 0;
        for (PhotoStore s : stores()) n += s.count();
        return n;
    }

    /** Photos came in or left: the running slideshow carries on with the new list. */
    void onPhotosChanged() {
        if (photos.running() && photoCount() > 0) photos.reload();
        else if (PHOTOS.equals(mode())) applyMode();
    }

    /** No photo yet: the light of the hour stands in rather than a black screen. */
    private void applyMode() {
        String mode = mode();
        photos.stop();
        boolean showing = PHOTOS.equals(mode) && started && photos.start(stores());
        photoLayer.setVisibility(showing ? View.VISIBLE : View.GONE);
        boolean picture = showing || SKY.equals(mode) && wallpaper.present();
        host.onBackground(BLACK.equals(mode) ? HomeScene.BLACK : picture ? HomeScene.PHOTO : HomeScene.LIGHT);
    }

    private void setMode(String mode) {
        prefs.edit().putString("ambiance", mode).apply();
        applyMode();
    }

    // ---------------------------------------------------------------- menu

    /** A menu being built: each row with what it does. */
    private final class Rows {
        private final List<SideMenu.Item> items = new ArrayList<>();
        private final List<Runnable> actions = new ArrayList<>();

        SideMenu.Item add(String label, boolean enabled, Runnable action) {
            SideMenu.Item item = new SideMenu.Item(label, enabled);
            items.add(item);
            actions.add(action);
            return item;
        }

        void show(String title, int at) { menu.show(title, items, at, i -> actions.get(i).run()); }
    }

    void showPeople() { people.show(); }

    void showMenu() {
        int phone = store.count();
        String mode = mode();
        Rows rows = new Rows();
        rows.add("Lumière vraie", true, () -> setMode(SKY)).picture(swatch(SKY), SKY.equals(mode));
        rows.add("Photos (" + photoCount() + ")", true, this::choosePhotos).picture(swatch(PHOTOS), PHOTOS.equals(mode));
        rows.add("Noir", true, () -> setMode(BLACK)).picture(swatch(BLACK), BLACK.equals(mode));
        rows.add(host.hasNote() ? "Écrire un autre mot" : "Écrire un mot", true, host::writeNote).under("Le mot de la famille");
        if (host.hasNote()) rows.add("Retirer du panneau", true, host::eraseNote);
        int notes = NoteBook.count(context.getFilesDir());
        if (notes > 0) rows.add("Derniers mots", true, () -> host.showPanel(new NotePanel(context, host::onNote, host::closePanel))).note("" + notes);
        if (RelayLink.configured(context.getFilesDir())) rows.add("Écrire de loin", true, () -> host.showPanel(new FarPanel(context, relay.link(), main, host::closePanel))).note(relay.troubled() ? "relais injoignable" : "relié");
        rows.add("Ajouter depuis le téléphone", true, () -> addPhotos(false)).under("Photos");
        if (album.configured()) rows.add("Album iCloud", true, this::showAlbum).note(album.count() + " photos");
        rows.add("Trier celles du téléphone", phone > 0, this::reviewPhotos).note(phone == 0 ? "aucune" : "" + phone);
        if (phone > 0) rows.add("Supprimer celles du téléphone", true, this::confirmDelete);
        rows.add("Ajouter ou retirer quelqu'un", true, () -> chooseFamily(0)).note(FamilyMembers.shown(prefs).size() + " au pied de l'horloge").under("La famille");
        String offer = FamilyMenu.offer(context); // the same as choosing them
        if (!offer.isEmpty()) rows.add(offer, true, people::show);
        rows.add("Ajouter ou retirer une ville", true, () -> new CityMenu(context, menu, host::onCities).show(0)).note(Cities.rows(context).size() + " villes").under("Les villes");
        if (host.hiddenApps() > 0) rows.add("Applis masquées", true, host::showHiddenApps).note("" + host.hiddenApps()).under("Les applis");
        LocalDate today = LocalDate.now();
        Feast feast = Feast.at(today);
        if (feast != null) rows.add(feast.label, true, () -> {
            feast.toggle(prefs, today);
            host.onSeason();
        }).note(feast.up(prefs, today) ? feast.until : "rangé").under("Les fêtes");
        SideMenu.Item decors = rows.add("Essayer un décor", true, () -> new FeastMenu(context, prefs, menu, host::onSeason).show());
        Feast tried = Feast.tried(prefs, today);
        if (tried != null) decors.note(tried.name);
        if (feast == null) decors.under("Les fêtes");
        Family family = Birthdays.family(context.getFilesDir());
        String next = Birthdays.next(family, today), party = Birthdays.today(family, today);
        rows.add("Anniversaires", true, host::openFamily).note(next.isEmpty() ? "à compléter" : next);
        if (!party.isEmpty()) rows.add("Décor d'anniversaire", true, () -> {
            Birthdays.toggle(prefs, today);
            host.onSeason();
        }).note(Birthdays.shown(prefs, family, today).isEmpty() ? "rangé" : party);
        String update = updates.waiting();
        rows.add("Options", true, () -> new OptionMenu(context, menu, main, host).show(0)).note(Option.count(context.getFilesDir()) + " sur " + Option.values().length).under("Aller plus loin");
        if (!update.isEmpty()) rows.add("Mettre à jour", true, () -> host.showPanel(updates.panel())).note("version " + update);
        rows.add("Passer au repos maintenant", true, calm::sleepNow).under("Repos");
        rows.add("Repos après 3 min", true, () -> calm.setEnabled(!calm.enabled())).note(calm.enabled() ? "oui" : "non");
        rows.show("Ambiance", SKY.equals(mode) ? 0 : PHOTOS.equals(mode) ? 1 : 2);
    }

    /** Everyone there could be, with a line under those who are there; OK adds or takes away. */
    private void chooseFamily(int at) {
        List<FamilyMembers.Member> here = FamilyMembers.shown(prefs);
        Rows rows = new Rows();
        for (int i = 0; i < FamilyMembers.ALL.length; i++) {
            FamilyMembers.Member m = FamilyMembers.ALL[i];
            int index = i;
            SideMenu.Item item = rows.add(m.name, true, () -> {
                FamilyMembers.toggle(prefs, m);
                host.showFamily(FamilyMembers.shown(prefs));
                chooseFamily(index);
            }).picture(portrait(m, here.contains(m)), here.contains(m));
            if (i % 3 == 0) item.under(i == 0 ? "OK ajoute ou retire" : "");
        }
        rows.show("La famille", at);
    }

    /** On the colour of the ground when the figure is there, on a dark one when it is not. */
    private Bitmap portrait(FamilyMembers.Member m, boolean here) {
        Bitmap bmp = Bitmap.createBitmap(232, 118, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(here ? 0xFF86BD68 : 0xFF12392F);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        paint.setAlpha(here ? 255 : 120);
        try (java.io.InputStream in = context.getAssets().open("family/" + m.file() + ".webp")) {
            float side = m.kind == FamilyMembers.WINGED ? 150 : 112;
            c.drawBitmap(android.graphics.BitmapFactory.decodeStream(in), null, new RectF(116 - side / 2, 116 - side, 116 + side / 2, 116), paint);
        } catch (java.io.IOException ignored) { // shipped with the app
        }
        return bmp;
    }

    /** A small picture of each background. */
    private Bitmap swatch(String kind) {
        Bitmap bmp = Bitmap.createBitmap(232, 118, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFF050908);
        if (SKY.equals(kind)) {
            Paint paint = new Paint();
            paint.setShader(new LinearGradient(0, 0, 0, 56, 0xFF3AA893, 0xFFF3E3A0, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, 232, 56, paint);
            paint.setShader(new LinearGradient(0, 56, 0, 118, 0xFFCDC866, 0xFF5F9A52, Shader.TileMode.CLAMP));
            c.drawRect(0, 56, 232, 118, paint);
        } else if (PHOTOS.equals(kind)) {
            Bitmap photo = firstPhoto();
            c.drawColor(0xFF2C5A4C);
            if (photo != null) {
                float k = Math.max(232f / photo.getWidth(), 118f / photo.getHeight()), w = photo.getWidth() * k, h = photo.getHeight() * k;
                c.drawBitmap(photo, null, new RectF((232 - w) / 2, (118 - h) / 2, (232 + w) / 2, (118 + h) / 2), new Paint(Paint.FILTER_BITMAP_FLAG));
            }
        }
        return bmp;
    }

    private Bitmap firstPhoto() {
        for (PhotoStore s : stores()) if (s.count() > 0) return Wallpaper.decode(s.list().get(0).getAbsolutePath(), 232);
        return null;
    }

    /** The household's own photos, or those of a theme: never mixed. */
    private void choosePhotos() {
        int phone = store.count(), cloud = album.count();
        boolean several = album.configured();
        Rows rows = new Rows();
        rows.add("Du téléphone", true, phone > 0 ? () -> showPhotosFrom(several ? PHONE : ALL) : () -> addPhotos(true)).note(phone > 0 ? "" + phone : "en ajouter").under("Les nôtres");
        if (several) {
            rows.add("Album iCloud", cloud > 0, () -> showPhotosFrom(ALBUM)).note("" + cloud);
            rows.add("Toutes", phone + cloud > 0, () -> showPhotosFrom(ALL)).note("" + (phone + cloud));
        }
        rows.add("Un thème", true, themes::show).note(theme.store().count() > 0 ? theme.name() : "").under("D'internet");
        rows.add("Changer de photo", true, this::choosePace).note(pace(paceSeconds())).under("Le rythme");
        String now = source();
        int last = several ? 3 : 1;
        rows.show("Quelles photos ?", THEME.equals(now) ? last : !several || PHONE.equals(now) ? 0 : ALBUM.equals(now) ? 1 : 2);
    }

    private static final int[] PACES = {10, 20, 30, 60, 120, 300, 900};

    private int paceSeconds() { return prefs.getInt("photo_seconds", 60); }

    static String pace(int seconds) {
        return seconds < 60 ? "toutes les " + seconds + " s" : seconds == 60 ? "toutes les minutes" : "toutes les " + seconds / 60 + " min";
    }

    private void choosePace() {
        Rows rows = new Rows();
        int at = 0;
        for (int i = 0; i < PACES.length; i++) {
            int seconds = PACES[i];
            if (seconds == paceSeconds()) at = i;
            rows.add(pace(seconds).replace("toutes", "Toutes"), true, () -> {
                prefs.edit().putInt("photo_seconds", seconds).apply();
                photos.every(seconds);
                host.announce("Une nouvelle photo " + pace(seconds));
            }).note(seconds == paceSeconds() ? "en ce moment" : "");
        }
        rows.show("Changer de photo", at);
    }

    private void showPhotosFrom(String source) {
        prefs.edit().putString("photos_from", source).apply();
        setMode(PHOTOS);
    }

    private void showAlbum() {
        long at = album.lastSync();
        String when = album.problem() != null ? album.problem() : at == 0 ? "Pas encore à jour"
                : "À jour : " + new SimpleDateFormat("d MMMM 'à' HH:mm", Locale.FRANCE).format(new Date(at));
        Rows rows = new Rows();
        rows.add(when, false, () -> {});
        rows.add("Mettre à jour maintenant", true, this::syncAlbum);
        rows.show("Album iCloud", 1);
    }

    private void syncAlbum() {
        toast("Mise à jour de l'album…");
        album.sync(() -> {
            toast(album.problem() != null ? album.problem() : "Album à jour : " + album.count() + " photos");
            onPhotosChanged();
        });
    }

    private void reviewPhotos() {
        host.showPanel(new PhotoReview(context, store, io, main, this::onPhotosChanged));
    }

    private void addPhotos(boolean thenShow) {
        host.showPanel(new PairingPanel(context, store, PairingPanel.PHOTOS, main, host::closePanel, () -> {
            if (thenShow && store.count() > 0) showPhotosFrom(ALL);
            else onPhotosChanged(); // new photos join the slideshow
        }, host::onNote, name -> {}));
    }

    private void confirmDelete() {
        Rows rows = new Rows();
        rows.add("Oui, supprimer les " + store.count(), true, () -> {
            store.deleteAll();
            toast("Photos supprimées");
            onPhotosChanged();
        });
        rows.add("Annuler", true, () -> {});
        rows.show("Supprimer les photos du téléphone ?", 1);
    }

    private void toast(String text) { Toast.makeText(context, text, Toast.LENGTH_SHORT).show(); }
}
