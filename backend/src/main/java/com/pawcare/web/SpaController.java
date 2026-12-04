package com.pawcare.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 三端共用同一个 SPA，进入任意端的前端路由都返回 index.html，由前端 hash 路由接管。
 */
@Controller
public class SpaController {
    @GetMapping({"/", "/u/**", "/v/**", "/admin/**"})
    public String index() {
        return "forward:/index.html";
    }
}
