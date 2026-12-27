package com.fishbowl.spending.dashboard;

import com.fishbowl.spending.auth.CurrentUser;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    /** @param today the date where the user is, which can differ from the server's */
    @GetMapping("/api/dashboard")
    public DashboardResponse get(
            @AuthenticationPrincipal CurrentUser user, @RequestParam YearMonth month, @RequestParam LocalDate today) {
        return dashboard.summarize(user.id(), month, today);
    }
}
