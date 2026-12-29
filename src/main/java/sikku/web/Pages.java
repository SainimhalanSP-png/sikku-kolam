package sikku.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Puts each page inside the same frame: the header, the menu and the footer live in pages/frame.html, and the part
 * that differs in a file of its own. The first line of that file is the page's title. {dots} stands for the controls
 * for laying dots, which two pages share. {trying} is empty, except on a copy for visitors, where it says that nothing
 * written there lasts.
 */
@Controller
class Pages implements ErrorController {

    private static final MediaType HTML = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

    private final boolean forVisitors;

    Pages(@Value("${sikku.visitors}") boolean forVisitors) {
        this.forVisitors = forVisitors;
    }

    @GetMapping({"/", "/draw", "/notebook", "/kolam/{id}", "/add", "/photo", "/compare", "/rules", "/account", "/sheet"})
    ResponseEntity<String> page(HttpServletRequest request) throws IOException {
        String[] path = request.getRequestURI().split("/");
        return ResponseEntity.ok().contentType(HTML).body(framed(path.length < 2 ? "home" : path[1]));
    }

    /** Spring sends every address that does not exist here, and anything that went wrong outside the API. */
    @RequestMapping("/error")
    ResponseEntity<String> lost(HttpServletRequest request) throws IOException {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        return ResponseEntity.status(status instanceof Integer code ? code : 404).contentType(HTML).body(framed("lost"));
    }

    private String framed(String name) throws IOException {
        String[] parts = read(name).split("\n", 2);
        String trying = read("trying").strip();
        return read("frame")
                .replace("{title}", parts[0].strip())
                .replace("{page}", name)
                .replace("{copy}", forVisitors ? " trying" : "")
                .replace("{kept}", forVisitors ? trying : "Drawings and records stay on this site’s own computer.")
                .replace("href=\"/" + name + "\" data-menu", "href=\"/" + name + "\" aria-current=\"page\" data-menu")
                .replace("{content}", parts[1])
                .replace("{dots}", read("dots"))
                .replace("{trying}", forVisitors ? "<p class=\"answer\">" + trying + "</p>" : "");
    }

    private static String read(String name) throws IOException {
        return new ClassPathResource("pages/" + name + ".html").getContentAsString(StandardCharsets.UTF_8);
    }
}
