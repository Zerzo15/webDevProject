package com.example.webApplication.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards SPA client-side routes to index.html in single-origin production builds.
 */
@Controller
public class SpaForwardController {

    @GetMapping({
        "/{segment:^(?!api$|assets$|error$|uploads$)[^.]*}",
        "/{segment:^(?!api$|assets$|error$|uploads$)[^.]*}/**"
    })
    public String forwardSpa() {
        return "forward:/index.html";
    }
}
