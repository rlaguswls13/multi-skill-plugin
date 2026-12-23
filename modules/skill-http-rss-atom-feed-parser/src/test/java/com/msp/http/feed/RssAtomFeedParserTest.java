package com.msp.http.feed;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RssAtomFeedParserTest {

    @Test
    void buildsAndParsesRss2Feed() {
        String xml = RssAtomFeedParser.buildRss2("Tech Blog", "https://blog.example.com", "Updates",
                List.of(new RssAtomFeedParser.FeedItem("Hello", "https://blog.example.com/1", "id-1", "Mon, 23 Dec 2026", "Body")));
        var feed = RssAtomFeedParser.parse(xml);
        assertEquals(RssAtomFeedParser.FeedType.RSS_2_0, feed.type());
        assertEquals("Tech Blog", feed.title());
        assertEquals(1, feed.items().size());
        assertEquals("Hello", feed.items().get(0).title());
    }

    @Test
    void parsesAtom1Feed() {
        String atom = """
                <feed xmlns="http://www.w3.org/2005/Atom">
                  <title>Atom News</title>
                  <link href="https://news.example.com/"/>
                  <entry>
                    <title>Release 2.0</title>
                    <link href="https://news.example.com/r2"/>
                    <id>urn:uuid:1</id>
                    <updated>2026-12-23T00:00:00Z</updated>
                    <summary>Shipped</summary>
                  </entry>
                </feed>
                """;
        var feed = RssAtomFeedParser.parse(atom);
        assertEquals(RssAtomFeedParser.FeedType.ATOM_1_0, feed.type());
        assertEquals("https://news.example.com/", feed.link());
        assertEquals("Release 2.0", feed.items().get(0).title());
    }

    @Test
    void rejectsXxeDoctype() {
        String xxe = "<!DOCTYPE foo [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><rss><channel></channel></rss>";
        assertThrows(IllegalArgumentException.class, () -> RssAtomFeedParser.parse(xxe));
    }
}
