package io.github.fjgtalampas.dasurvia.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** The page decides what its own addresses show, so the server answers each of them with the same page. */
@Controller
class PageController {

    @GetMapping("/clinics/{slug}")
    String page() {
        return "forward:/index.html";
    }
}
