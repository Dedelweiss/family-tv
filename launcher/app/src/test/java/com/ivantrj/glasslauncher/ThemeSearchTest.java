package com.ivantrj.glasslauncher;

import org.json.JSONObject;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ThemeSearchTest {

    private static String page(String title, int index, String props) {
        return "{\"title\":\"" + title + "\",\"index\":" + index + ",\"description\":\"d\",\"pageprops\":" + props + "}";
    }

    private static List<ThemeSearch.Subject> subjects(String name, String redirects, String... pages) throws Exception {
        return ThemeSearch.subjects(name, new JSONObject("{\"query\":{\"redirects\":[" + redirects + "],\"pages\":[" + String.join(",", pages) + "]}}"));
    }

    @Test
    public void aClearNameIsOneSubject() throws Exception {
        String eiffel = page("Tour Eiffel", 1, "{\"wikibase_item\":\"Q243\"}"), other = page("Tour Eiffel de Paris", 2, "{\"wikibase_item\":\"Q1\"}");
        List<ThemeSearch.Subject> found = subjects("tour eiffel", "", other, eiffel);
        assertEquals(1, found.size());
        assertEquals("Q243", found.get(0).id);
        assertEquals("Q40609", subjects("aurore boreale", "{\"from\":\"Aurore boréale\",\"to\":\"Aurore polaire\"}", page("Aurore polaire", 1, "{\"wikibase_item\":\"Q40609\"}")).get(0).id);
    }

    @Test
    public void severalMeaningsAreAsked() throws Exception {
        List<ThemeSearch.Subject> found = subjects("Mercure", "", page("Mercure", 1, "{\"disambiguation\":\"\",\"wikibase_item\":\"Q9\"}"),
                page("Mercure (planète)", 2, "{\"wikibase_item\":\"Q308\"}"));
        assertEquals("Q308", found.get(0).id);
        assertEquals("", found.get(1).id); // the words as they are
        assertEquals(1, ThemeSearch.subjects("voitures anciennes", new JSONObject("{\"batchcomplete\":true}")).size());
    }

    @Test
    public void onlyLargePhotosForEverybody() throws Exception {
        String ok = "{\"title\":\"File:Chat.jpg\",\"index\":1,\"imageinfo\":[{\"width\":4000,\"height\":3000,\"mime\":\"image/jpeg\",\"thumburl\":\"https://upload.wikimedia.org/a.jpg\","
                + "\"extmetadata\":{\"Artist\":{\"value\":\"<a href=\\\"x\\\">Ana &amp; Bob</a>\"},\"LicenseShortName\":{\"value\":\"CC BY 4.0\"},\"Categories\":{\"value\":\"Cats|Quality images|Files with coordinates missing SDC location of creation|Pages with maps\"}}}]}";
        String answer = "{\"query\":{\"pages\":[" + ok + "," + ok.replace("Chat.jpg", "Flag of cats.jpg") + "," + ok.replace("3000", "5000") + "," + ok.replace("Cats|", "Nude people|") + ","
                + ok.replace("upload.wikimedia.org", "example.org") + "]}}";
        List<ThemeSearch.Picture> found = ThemeSearch.commons(new JSONObject(answer));
        assertEquals(1, found.size());
        assertEquals("Photo : Ana & Bob, CC BY 4.0", found.get(0).credit);
        assertEquals("Photo : Icemuon, CC BY 3.0", ThemeSearch.credit("User en:User:Icemuon , cropped by User:Ana", "CC BY 3.0"));
        assertEquals("Photo : NASA, Public domain", ThemeSearch.credit("NASA (Crew of STS-39)", "Public domain"));
        assertEquals(1, ThemeSearch.commons(new JSONObject(answer.replace("upload.wiki", "thumb.wiki"))).size());
    }

    @Test
    public void unwantedWordsAreWholeWords() throws Exception {
        assertTrue(ThemeSearch.unwanted("Bretagne region location map"));
        assertTrue(ThemeSearch.unwanted("Carte de la Bretagne"));
        assertFalse(ThemeSearch.unwanted("Beach in Sussex, Dead Sea, planet, Mapo bridge"));
        assertFalse(ThemeSearch.fits(1200, 800));
        assertTrue(ThemeSearch.fits(1920, 1080));
    }

    @Test
    public void wordsGoToOpenverse() throws Exception {
        String r = "{\"results\":[{\"title\":\"Old car\",\"url\":\"https://live.example.org/1.jpg\",\"creator\":null,\"license\":\"by-sa\",\"width\":4000,\"height\":2500,\"mature\":false,\"tags\":[{\"name\":\"car\"}]}]}";
        assertEquals("Photo : auteur inconnu, CC BY-SA", ThemeSearch.openverse(new JSONObject(r)).get(0).credit);
        assertEquals(0, ThemeSearch.openverse(new JSONObject(r.replace("https", "http"))).size());
    }

    @Test
    public void whatThePhotoIsAboutComesFirst() {
        ThemeSearch.Subject mountain = new ThemeSearch.Subject("Q8502", "Montagne", "Mountain", "");
        ThemeSearch.Picture train = new ThemeSearch.Picture("a", "", "File:Train.jpg | Locomotives"), peak = new ThemeSearch.Picture("b", "", "File:Peak.jpg | Mountains of Peru");
        assertEquals(List.of(peak), ThemeSearch.about(mountain, List.of(train, peak)));
        assertEquals(1, ThemeSearch.about(new ThemeSearch.Subject("Q40609", "Aurore boréale", "", ""), List.of(new ThemeSearch.Picture("c", "", "File:Aurore Boreale 1.jpg"))).size());
    }
}
