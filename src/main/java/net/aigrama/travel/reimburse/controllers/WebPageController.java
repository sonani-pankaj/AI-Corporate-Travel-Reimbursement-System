package net.aigrama.travel.reimburse.controllers;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class WebPageController {

    @GetMapping("/")
    public String home(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated() && !"anonymousUser".equals(authentication.getName())) {
            return "redirect:/employee/dashboard";
        }
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String register() {
        return "register";
    }

    @GetMapping("/employee/dashboard")
    public String employeeDashboard(Authentication authentication, Model model) {
        model.addAttribute("userEmail", authentication == null ? "" : authentication.getName());
        return "employee-dashboard";
    }

    @GetMapping("/employee/submit")
    public String submitReimbursement(Authentication authentication, Model model) {
        model.addAttribute("userEmail", authentication == null ? "" : authentication.getName());
        return "submit-reimbursement";
    }

    @GetMapping("/employee/upload")
    public String uploadReceipts(Authentication authentication, Model model) {
        model.addAttribute("userEmail", authentication == null ? "" : authentication.getName());
        return "upload-receipts";
    }

    @GetMapping("/manager/review")
    public String managerReview(Authentication authentication, Model model) {
        model.addAttribute("userEmail", authentication == null ? "" : authentication.getName());
        return "manager-review";
    }

    @GetMapping("/finance/dashboard")
    public String financeDashboard(Authentication authentication, Model model) {
        model.addAttribute("userEmail", authentication == null ? "" : authentication.getName());
        return "finance-dashboard";
    }

    @GetMapping("/ai/summary-panel")
    public String aiSummaryPanel(Authentication authentication, Model model) {
        model.addAttribute("userEmail", authentication == null ? "" : authentication.getName());
        return "ai-summary-panel";
    }
}
