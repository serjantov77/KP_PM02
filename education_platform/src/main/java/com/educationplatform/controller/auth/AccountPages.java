package com.educationplatform.controller.auth;

import com.educationplatform.dto.Credentials;
import com.educationplatform.security.AuthenticatedUser;
import com.educationplatform.service.AccountService;
import com.educationplatform.exception.ApiException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AccountPages {
    private final AccountService accounts;

    public AccountPages(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/")
    String home(@AuthenticationPrincipal AuthenticatedUser user) {
        if (user == null) return "redirect:/login";
        return user.role().name().equals("ADMIN") ? "redirect:/admin" : "redirect:/student";
    }

    @GetMapping({"/login", "/register"})
    String form(@AuthenticationPrincipal AuthenticatedUser user, jakarta.servlet.http.HttpServletRequest req, Model m) {
        m.addAttribute("signup", req.getServletPath().equals("/register"));
        return user == null ? "auth/form" : "redirect:/";
    }

    @PostMapping("/register")
    String register(@RequestParam String login, @RequestParam String fullName, @RequestParam String password, Model m) {
        try {
            accounts.register(new Credentials(login, fullName, password));
            return "redirect:/login?registered";
        } catch (ApiException ex) {
            m.addAttribute("signup", true).addAttribute("problem", ex.error())
                    .addAttribute("login", login).addAttribute("fullName", fullName);
            return "auth/form";
        }
    }

    @RequestMapping({"/401", "/403", "/404"})
    String error(jakarta.servlet.http.HttpServletRequest req, jakarta.servlet.http.HttpServletResponse res, Model m) {
        int status = Integer.parseInt(req.getServletPath().substring(1));
        res.setStatus(status);
        m.addAttribute("status", status);
        return "error";
    }
}
