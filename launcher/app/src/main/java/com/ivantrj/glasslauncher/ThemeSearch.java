package com.ivantrj.glasslauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Free photos of a subject, without an account. Wikipedia turns the name into a subject, Wikimedia
 * Commons knows which photos show it and which were judged good. Openverse, ten searches a day,
 * is for words that are no subject. Only the name typed by the family leaves the TV.
 */
final class ThemeSearch {

    static final class Subject {
        final String id, name, english, line; // id: "Q146", or "" to look for the words as they are

        Subject(String id, String name, String english, String line) {
            this.id = id;
            this.name = name;
            this.english = english;
            this.line = line;
        }
    }

    static final class Picture {
        final String url, credit;
        final String about; // its title and categories

        Picture(String url, String credit, String about) {
            this.url = url;
            this.credit = credit;
            this.about = about;
        }
    }

    private static final String COMMONS = "https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2",
            WIKIPEDIA = "https://fr.wikipedia.org/w/api.php?action=query&format=json&formatversion=2",
            FILE = "&prop=imageinfo&iiprop=size%7Cmime%7Curl%7Cextmetadata&iiextmetadatafilter=Artist%7CLicenseShortName%7CCategories&iiurlwidth=1920";
    private static final int LEAST_WIDE = 1600;
    /** Not photos, though they show the subject. */
    private static final Pattern DRAWN = Pattern.compile("\\b(maps?|carte (de|du|des|topo)\\w*|locator|flags?|drapeaux?|logos?|icons?|diagrams?|charts?|coats? of arms|blasons?|wappen|karte|signatures?|stamps?|scans?|"
            + "screenshots?|posters?|plans?|manuscripts?|newspapers?|documents?|engravings?|museum objects|book covers?|panneaux?|x-rays?|radiographs?)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern HOUSEKEEPING = Pattern.compile("\\bSDC\\b|^(files|images|pages|media|photos) (with|from|by|using|supported|needing|uploaded)|^(uploaded|taken|self-published|license|cc-|quality images by|featured pictures by)", Pattern.CASE_INSENSITIVE);
    /** Not for a living room with children. */
    private static final Pattern ADULT = Pattern.compile("\\b(nud(e|es|ity|ist|ists|ism)|naked|topless|sex|sexual|sexuality|erotic\\w*|porn\\w*|fetish\\w*|bdsm|lingerie|genital\\w*|penis\\w*|vulva\\w*|vagina\\w*|breasts?|buttocks|"
            + "masturbat\\w*|prostitut\\w*|mating|copulat\\w*|corpses?|cadavers?|carcass\\w*|dead (people|bod\\w+|animals|birds|mammals|cats|dogs)|autops\\w*|wounds?|injur\\w*|gore|execution\\w*|torture\\w*|slaughter\\w*|"
            + "massacres?|suicides?|surger\\w*|taxidermy|roadkill|swastikas?|nazi\\w*)\\b", Pattern.CASE_INSENSITIVE);

    private ThemeSearch() {}

    // ---------------------------------------------------------------- the subject

    static String subjects(String name) {
        return WIKIPEDIA + "&generator=prefixsearch&gpslimit=6&redirects=1&prop=pageprops%7Cdescription%7Clanglinks&lllang=en&lllimit=6&ppprop=wikibase_item%7Cdisambiguation&gpssearch=" + encode(name);
    }

    /** One when the name says it all, several to choose from, or the words themselves. */
    static List<Subject> subjects(String name, JSONObject answer) {
        JSONObject query = answer.optJSONObject("query");
        List<JSONObject> pages = sorted(query == null ? null : query.optJSONArray("pages"));
        JSONArray redirects = query == null ? null : query.optJSONArray("redirects");
        List<Subject> found = new ArrayList<>();
        boolean unclear = false;
        for (JSONObject p : pages) {
            JSONObject props = p.optJSONObject("pageprops");
            String title = p.optString("title"), id = props == null ? "" : props.optString("wikibase_item");
            boolean said = plain(title).equals(plain(name)) || redirected(redirects, name, title);
            if (props != null && props.has("disambiguation")) {
                unclear |= said;
                continue;
            }
            if (!id.matches("Q\\d+")) continue;
            Subject s = new Subject(id, title, english(p), p.optString("description"));
            if (said && !unclear) return List.of(s);
            found.add(s);
        }
        found.add(new Subject("", name, "", "chercher ces mots tels quels"));
        return found;
    }

    /** Most of Commons is written in English. */
    private static String english(JSONObject page) {
        JSONArray links = page.optJSONArray("langlinks");
        return links == null || links.length() == 0 ? "" : links.optJSONObject(0).optString("title").replaceAll(" ?\\(.*", "");
    }

    private static boolean redirected(JSONArray redirects, String name, String title) {
        for (int i = 0; redirects != null && i < redirects.length(); i++) {
            JSONObject r = redirects.optJSONObject(i);
            if (r.optString("to").equals(title) && plain(r.optString("from")).equals(plain(name))) return true;
        }
        return false;
    }

    /** Without case nor accents: the remote writes few of them. */
    private static String plain(String s) {
        return Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.FRENCH);
    }

    // ---------------------------------------------------------------- the pictures

    /** Those that show it, and were judged good by the people of Commons if {@code best}. */
    static String showing(String id, boolean best) {
        return COMMONS + FILE + "&generator=search&gsrnamespace=6&gsrlimit=50&gsrsearch=" + encode("haswbstatement:P180=" + id + (best ? " haswbstatement:P6731" : "") + " filetype:bitmap");
    }

    /** Those of its article: few, but chosen. Good for a region or a country. */
    static String article(String title) { return WIKIPEDIA + FILE + "&generator=images&redirects=1&gimlimit=50&titles=" + encode(title); }

    static List<Picture> commons(JSONObject answer) {
        List<Picture> out = new ArrayList<>();
        JSONObject query = answer.optJSONObject("query");
        for (JSONObject p : sorted(query == null ? null : query.optJSONArray("pages"))) {
            JSONArray infos = p.optJSONArray("imageinfo");
            JSONObject i = infos == null ? null : infos.optJSONObject(0), more = i == null ? null : i.optJSONObject("extmetadata");
            if (more == null || !"image/jpeg".equals(i.optString("mime")) || !fits(i.optInt("width"), i.optInt("height"))) continue;
            String about = p.optString("title").replace('_', ' ') + " | " + subjectsOnly(value(more, "Categories"));
            if (unwanted(about)) continue;
            String url = i.optString("thumburl", i.optString("url"));
            if (url.matches("https://(upload|thumb)\\.wikimedia\\.org/.+")) out.add(new Picture(url, credit(value(more, "Artist"), value(more, "LicenseShortName")), about));
        }
        return out;
    }

    /** Commons also files photos by camera, contest and missing data: "Files with coordinates missing SDC location of creation". */
    private static String subjectsOnly(String categories) {
        StringBuilder out = new StringBuilder();
        for (String c : categories.split("\\|")) if (!HOUSEKEEPING.matcher(c).find()) out.append(c).append(" | ");
        return out.toString();
    }

    static String words(String words) {
        return "https://api.openverse.org/v1/images/?page_size=20&aspect_ratio=wide&size=large&category=photograph&mature=false&q=" + encode(words);
    }

    static List<Picture> openverse(JSONObject answer) {
        List<Picture> out = new ArrayList<>();
        JSONArray results = answer.optJSONArray("results");
        for (int i = 0; results != null && i < results.length(); i++) {
            JSONObject r = results.optJSONObject(i);
            StringBuilder about = new StringBuilder(r.optString("title"));
            JSONArray tags = r.optJSONArray("tags");
            for (int t = 0; tags != null && t < tags.length(); t++) about.append(" | ").append(tags.optJSONObject(t).optString("name"));
            if (r.optBoolean("mature") || !fits(r.optInt("width"), r.optInt("height")) || unwanted(about.toString())) continue;
            String license = r.optString("license").toUpperCase(Locale.ROOT);
            if (r.optString("url").startsWith("https://")) {
                out.add(new Picture(r.optString("url"), credit(r.isNull("creator") ? "" : r.optString("creator"), license.equals("CC0") || license.equals("PDM") ? license : "CC " + license), about.toString()));
            }
        }
        return out;
    }

    /** A train before a mountain shows a mountain too: those that are about the subject are named after it. */
    static List<Picture> about(Subject s, List<Picture> all) {
        String words = Pattern.quote(plain(s.name)) + (s.english.length() < 3 ? "" : "|" + Pattern.quote(plain(s.english).replaceAll("y$", "")));
        Pattern named = Pattern.compile("\\b(" + words + ")");
        List<Picture> out = new ArrayList<>();
        for (Picture p : all) if (named.matcher(plain(p.about)).find()) out.add(p);
        return out;
    }

    /** Lying down, and large enough for the TV. */
    static boolean fits(int w, int h) { return w >= LEAST_WIDE && h > 0 && w >= h * 1.2f && w <= h * 2.7f; }

    static boolean unwanted(String about) { return DRAWN.matcher(about).find() || ADULT.matcher(about).find(); }

    /** "Photo : Ana, CC BY-SA 4.0". Commons writes the author in HTML. */
    static String credit(String author, String license) {
        String a = author.replaceAll("<[^>]*>", " ").replace("&amp;", "&").replace("&#039;", "'").replace("&quot;", "\"").replace("&nbsp;", " ").replaceAll("(?i)\\b(user|benutzer|utilisateur) ?(?=\\w\\w:)|\\b(\\w\\w:)?(user|benutzer|utilisateur):", "").replaceAll("\\s+", " ").trim();
        a = a.split(" ?[(,;]", 2)[0].trim(); // the rest tells how the file came there
        if (a.length() > 28) a = a.substring(0, 27).trim() + "…";
        return "Photo : " + (a.isEmpty() ? "auteur inconnu" : a) + (license.isEmpty() ? "" : ", " + license);
    }

    private static String value(JSONObject more, String key) {
        JSONObject o = more.optJSONObject(key);
        return o == null ? "" : o.optString("value");
    }

    private static List<JSONObject> sorted(JSONArray pages) {
        List<JSONObject> out = new ArrayList<>();
        for (int i = 0; pages != null && i < pages.length(); i++) out.add(pages.optJSONObject(i));
        out.sort((a, b) -> Integer.compare(a.optInt("index"), b.optInt("index")));
        return out;
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
