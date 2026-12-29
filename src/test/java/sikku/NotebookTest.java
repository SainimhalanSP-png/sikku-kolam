package sikku;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.servlet.http.Cookie;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import sikku.kolam.Kolam;

/** The whole site from the outside: requests go in, answers come out, with an empty database in memory. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:${random.uuid}", "sikku.copies="})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NotebookTest {

    private static final String PASSWORD = "only for tests";
    private static final Cookie NOBODY = new Cookie("sikku", "no such session");

    @Autowired
    private MockMvc mvc;
    private Cookie keeper, writer, stranger;

    @BeforeAll
    void threePeopleJoin() throws Exception {
        keeper = join("Keeper");
        writer = join("Writer");
        stranger = join("Stranger");
    }

    private Cookie join(String name) throws Exception {
        return account("new", name, PASSWORD).andExpect(status().isOk()).andReturn().getResponse().getCookie("sikku");
    }

    private ResultActions account(String what, String name, String password) throws Exception {
        return mvc.perform(post("/api/account/" + what).contentType(APPLICATION_JSON)
                .content("{\"name\": \"%s\", \"password\": \"%s\"}".formatted(name, password)));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Cookie who, String json) throws Exception {
        return mvc.perform(request.cookie(who).contentType(APPLICATION_JSON).content(json));
    }

    private ResultActions open(String path, Cookie who) throws Exception {
        return mvc.perform(get(path).cookie(who));
    }

    private static String page(String credit) {
        return """
                {"code": "1-3-1.f", "name": "Star", "source": "told", "taughtBy": "Saroja", "relation": "grandmother",
                 "credit": "%s", "district": "Thanjavur", "strokes": "0:4c8", "agreed": true}""".formatted(credit);
    }

    private int add(Cookie who, String page) throws Exception {
        String answer = send(post("/api/entries"), who, page).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return Integer.parseInt(answer.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    private void show(int id) throws Exception {
        send(post("/api/entries/" + id + "/decision"), keeper, "{\"show\": true}").andExpect(status().isOk());
    }

    // ---- Accounts ----

    @Test
    void theFirstPersonToJoinKeepsTheNotebook() throws Exception {
        open("/api/account", keeper).andExpect(jsonPath("$.person.keeper").value(true));
        open("/api/account", writer).andExpect(jsonPath("$.person.keeper").value(false));
        open("/api/account", NOBODY).andExpect(content().json("{}"));
    }

    @Test
    void namesAreTakenOnlyOnce() throws Exception {
        account("new", "  wRITER ", PASSWORD).andExpect(status().isConflict());
        account("new", "Short", "1234567").andExpect(status().isBadRequest());
    }

    @Test
    void signingOutEndsTheSession() throws Exception {
        Cookie session = join("Leaver");
        open("/api/mine", session).andExpect(status().isOk());
        mvc.perform(post("/api/account/sign-out").cookie(session)).andExpect(status().isOk()).andExpect(cookie().maxAge("sikku", 0));
        open("/api/mine", session).andExpect(status().isUnauthorized());
    }

    @Test
    void fiveWrongPasswordsAreEnough() throws Exception {
        join("Forgetful");
        for (int i = 0; i < 5; i++) account("sign-in", "Forgetful", "wrong " + i).andExpect(status().isUnauthorized());
        account("sign-in", "Forgetful", PASSWORD).andExpect(status().isTooManyRequests());
        account("sign-in", "Writer", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void theSessionCookieIsOutOfReachForScripts() throws Exception {
        account("sign-in", "Stranger", PASSWORD).andExpect(cookie().httpOnly("sikku", true))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Lax")));
    }

    // ---- Writing in the notebook ----

    @Test
    void aNewPageWaitsForTheKeeper() throws Exception {
        int id = add(writer, page("name"));
        open("/api/entries/" + id, NOBODY).andExpect(status().isNotFound());
        open("/api/entries/" + id, stranger).andExpect(status().isNotFound());
        open("/api/entries/" + id, writer).andExpect(jsonPath("$.entry.status").value("waiting"));
        open("/api/waiting", writer).andExpect(status().isForbidden());
        open("/api/waiting", keeper).andExpect(jsonPath("$[*].id", hasItem(id)));
        send(post("/api/entries/" + id + "/decision"), writer, "{\"show\": true}").andExpect(status().isForbidden());
        show(id);
        open("/api/entries/" + id, NOBODY).andExpect(jsonPath("$.entry.name").value("Star")).andExpect(jsonPath("$.mine").value(false));
    }

    @Test
    void aPageCanBeSentBackWithAReason() throws Exception {
        int id = add(writer, page("name"));
        send(post("/api/entries/" + id + "/decision"), keeper, "{\"show\": false}").andExpect(status().isBadRequest());
        send(post("/api/entries/" + id + "/decision"), keeper, "{\"show\": false, \"reply\": \"Which town?\"}").andExpect(status().isOk());
        open("/api/entries/" + id, writer).andExpect(jsonPath("$.entry.reply").value("Which town?"));
        send(put("/api/entries/" + id), writer, page("name")).andExpect(jsonPath("$.status").value("waiting"));
        open("/api/entries/" + id, writer).andExpect(jsonPath("$.entry.reply").value(nullValue()));
    }

    @Test
    void theTeacherDecidesWhatOthersSee() throws Exception {
        for (String credit : List.of("name", "relation", "none")) {
            int id = add(writer, page(credit));
            show(id);
            ResultActions seen = open("/api/entries/" + id, NOBODY);
            seen.andExpect(jsonPath("$.entry.taughtBy").value(credit.equals("name") ? is("Saroja") : nullValue()));
            seen.andExpect(jsonPath("$.entry.relation").value(credit.equals("none") ? nullValue() : is("grandmother")));
            open("/api/entries/" + id, writer).andExpect(jsonPath("$.entry.taughtBy").value("Saroja"));
            String row = open("/api/notebook.csv", NOBODY).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)
                    .lines().filter(line -> line.startsWith(id + ",")).findFirst().orElseThrow();
            assertEquals(credit.equals("name"), row.contains("Saroja"), row);
        }
    }

    @Test
    void onlyTheWriterAndTheKeeperCanChangeAPage() throws Exception {
        int id = add(writer, page("name"));
        show(id);
        send(put("/api/entries/" + id), NOBODY, page("name")).andExpect(status().isUnauthorized());
        send(put("/api/entries/" + id), stranger, page("name")).andExpect(status().isForbidden());
        mvc.perform(delete("/api/entries/" + id).cookie(stranger)).andExpect(status().isForbidden());
        send(put("/api/entries/" + id), keeper, page("name")).andExpect(jsonPath("$.status").value("shown"));
        mvc.perform(delete("/api/entries/" + id).cookie(writer)).andExpect(status().isOk());
        open("/api/entries/" + id, writer).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"code\": \"1-3-1.f\", \"source\": \"told\", \"agreed\": false}",
        "{\"code\": \"1-3-1.0\", \"source\": \"own\", \"agreed\": false}",
        "{\"code\": \"1-3-1.f\", \"source\": \"published\", \"agreed\": false}",
        "{\"code\": \"1-3-1.f\", \"source\": \"starter\", \"agreed\": false}",
        "{\"code\": \"1-3-1.f\", \"source\": \"random\", \"agreed\": false}",
        "{\"code\": \"1-3-1.f\", \"source\": \"own\", \"strokes\": \"0:4c4\", \"agreed\": false}",
        "{\"code\": \"1-3-9.f\", \"source\": \"own\", \"agreed\": false}",
        "{\"code\": null, \"source\": \"own\", \"agreed\": false}",
        "not json"})
    void refusesPagesThatAreNotFinished(String page) throws Exception {
        send(post("/api/entries"), writer, page).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", not(emptyString())));
    }

    @Test
    void aPhotographDoesNotShowWhichWayTheHandWent() throws Exception {
        int id = add(writer, "{\"code\": \"1-3-1.f\", \"source\": \"photo\", \"taughtBy\": \"Saroja\", \"strokes\": \"0:4c8\", \"agreed\": false}");
        open("/api/entries/" + id, writer).andExpect(jsonPath("$.entry.source").value("photo"))
                .andExpect(jsonPath("$.entry.strokes").value(nullValue()))
                .andExpect(jsonPath("$.entry.taughtBy").value(nullValue()));
    }

    @Test
    void theSameKolamIsFoundHoweverItWasTurned() throws Exception {
        String way = "{\"code\": \"%s\", \"name\": \"%s\", \"source\": \"own\", \"agreed\": false}";
        int one = add(keeper, way.formatted("2-2.e", "First")), other = add(keeper, way.formatted("2-2.7", "Second"));
        open("/api/entries/" + one, NOBODY).andExpect(jsonPath("$.same[*].id", hasItem(other)));
    }

    // ---- Photographs ----

    @Test
    void aPhotographLosesWhatWasHiddenInIt() throws Exception {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2400, 1200, BufferedImage.TYPE_INT_RGB), "jpg", file);
        byte[] plain = file.toByteArray(), secret = "N 10.7870 E 79.1378".getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream tagged = new ByteArrayOutputStream();
        tagged.write(plain, 0, 2);
        tagged.write(new byte[] {(byte) 0xff, (byte) 0xfe, 0, (byte) (secret.length + 2)});
        tagged.write(secret);
        tagged.write(plain, 2, plain.length - 2);

        int id = add(writer, page("name"));
        String path = "/api/entries/" + id + "/photo";
        MockMultipartFile picture = new MockMultipartFile("picture", "floor.jpg", "image/jpeg", tagged.toByteArray());
        mvc.perform(multipart(path).file(picture).with(r -> { r.setMethod("PUT"); return r; }).cookie(stranger)).andExpect(status().isNotFound());
        mvc.perform(multipart(path).file(picture).with(r -> { r.setMethod("PUT"); return r; }).cookie(writer)).andExpect(status().isOk());
        open(path, NOBODY).andExpect(status().isNotFound());
        byte[] kept = open(path, writer).andExpect(content().contentType("image/jpeg")).andReturn().getResponse().getContentAsByteArray();
        assertFalse(new String(kept, StandardCharsets.ISO_8859_1).contains("79.1378"));
        assertEquals(1600, ImageIO.read(new ByteArrayInputStream(kept)).getWidth());
    }

    @Test
    void aFileThatIsNoPictureIsRefused() throws Exception {
        MockMultipartFile page = new MockMultipartFile("picture", "floor.jpg", "image/jpeg", "<script>".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/photo").file(page).param("rows", "2-2").param("dots", "0,0,1,0,0,1,1,1"))
                .andExpect(status().isBadRequest());
    }

    // ---- Everything else ----

    @Test
    void aNewNotebookIsNotEmpty() throws Exception {
        open("/api/entries?source=published", NOBODY).andExpect(jsonPath("$.total").value(20));
        open("/api/entries?source=random", NOBODY).andExpect(jsonPath("$.total").value(12));
        open("/api/entries?district=Dindigul", NOBODY).andExpect(jsonPath("$.total").value(7));
        open("/api/entries?source=starter&style=IDUKKU", NOBODY).andExpect(jsonPath("$.total").value(greaterThan(1)));
        open("/api/entries?q=stone floor", NOBODY).andExpect(jsonPath("$.cards[0].name").value("Kolam on a stone floor"));
    }

    @Test
    void whatPeopleTypeIsNeverRunAsSql() throws Exception {
        for (String text : List.of("' or 1=1 --", "%%", "s_ar", "x'; drop table entry; --", "\\")) {
            mvc.perform(get("/api/entries").param("q", text)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        }
        mvc.perform(get("/api/entries").param("district", "' or 1=1 --")).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void otherSitesCannotSendAnything() throws Exception {
        mvc.perform(post("/api/account/sign-out").cookie(writer).header("Sec-Fetch-Site", "cross-site")).andExpect(status().isForbidden());
        mvc.perform(post("/api/account/sign-out").cookie(writer).header("Origin", "https://elsewhere.example")).andExpect(status().isForbidden());
        open("/api/mine", writer).andExpect(status().isOk());
    }

    @Test
    void anyKolamCanBecomeOneLine() throws Exception {
        send(post("/api/one-line"), NOBODY, "{\"code\": \"5-5-5-5-5.0000000000\", \"keepSymmetry\": false}")
                .andExpect(jsonPath("$.changed", hasSize(24))).andExpect(jsonPath("$.fewest").value(true));
    }

    @Test
    void theExamplesOnTheRulesPageAreKolams() throws Exception {
        String html = open("/rules", NOBODY).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> codes = Pattern.compile("data-kolam=\"([^\"]+)\"").matcher(html).results()
                .flatMap(found -> Stream.of(found.group(1).split(" "))).toList();
        assertTrue(codes.size() > 5);
        for (String code : codes) assertEquals(code, Kolam.read(code).code());
    }

    @Test
    void everyPageOpens() throws Exception {
        List<String> titles = new ArrayList<>();
        for (String path : List.of("/", "/draw", "/notebook", "/kolam/1", "/add", "/photo", "/compare", "/rules", "/account", "/sheet")) {
            String html = open(path, NOBODY).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertFalse(html.contains("{"), path + " still has a gap in it");
            titles.add(html.replaceAll("(?s).*<title>(.*?)</title>.*", "$1"));
        }
        open("/error", NOBODY).andExpect(status().isNotFound()).andExpect(content().string(containsString("on-lost")));
        assertEquals(titles.size(), titles.stream().distinct().count(), titles.toString());
    }

    @Test
    void browsersAskWhetherThereIsANewerScript() throws Exception {
        for (String path : List.of("/js/cards.js", "/css/site.css")) {
            open(path, NOBODY).andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-cache"));
        }
    }
}
