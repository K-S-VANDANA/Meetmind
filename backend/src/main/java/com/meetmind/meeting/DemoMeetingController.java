package com.meetmind.meeting;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/demo")
public class DemoMeetingController {
    private final DemoMeetingService demos;

    public DemoMeetingController(DemoMeetingService demos) { this.demos = demos; }

    @PostMapping("/meeting")
    public MeetingController.MeetingResponse create(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to add demo content");
        }
        return MeetingController.MeetingResponse.from(demos.createForUser(userId));
    }
}
