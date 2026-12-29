package sikku;

import static org.hamcrest.Matchers.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** The copy that strangers can open on the internet. It forgets what they write, and none of them may decide for the others. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:${random.uuid}", "sikku.copies=", "sikku.visitors=true"})
@AutoConfigureMockMvc
class VisitorsCopyTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void theFirstToJoinDoesNotBecomeTheKeeper() throws Exception {
        Cookie first = mvc.perform(post("/api/account/new").contentType(APPLICATION_JSON)
                        .content("{\"name\": \"First\", \"password\": \"only for tests\"}"))
                .andExpect(jsonPath("$.keeper").value(false)).andReturn().getResponse().getCookie("sikku");
        mvc.perform(post("/api/entries").cookie(first).contentType(APPLICATION_JSON)
                        .content("{\"code\": \"1-3-1.f\", \"name\": \"Not for everybody\", \"source\": \"own\", \"agreed\": true}"))
                .andExpect(jsonPath("$.status").value("waiting"));
        mvc.perform(get("/api/waiting").cookie(first)).andExpect(status().isForbidden());
        mvc.perform(get("/api/entries").param("q", "Not for everybody")).andExpect(jsonPath("$.total").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/account", "/add"})
    void itsPagesSayThatNothingLasts(String path) throws Exception {
        mvc.perform(get(path)).andExpect(content().string(containsString("it forgets the accounts")))
                .andExpect(content().string(not(containsString("own computer"))));
    }
}
