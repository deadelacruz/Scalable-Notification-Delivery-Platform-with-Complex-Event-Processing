package com.notification.platform.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CEPResult {
    private boolean shouldProcess;
    private String action; // DROP, DELAY, PROCESS
    private String reason;
    private Instant delayUntil;
    
    public static CEPResult process() {
        return CEPResult.builder()
                .shouldProcess(true)
                .action("PROCESS")
                .build();
    }
    
    public static CEPResult drop(String reason) {
        return CEPResult.builder()
                .shouldProcess(false)
                .action("DROP")
                .reason(reason)
                .build();
    }
    
    public static CEPResult delay(Instant delayUntil, String reason) {
        return CEPResult.builder()
                .shouldProcess(false)
                .action("DELAY")
                .delayUntil(delayUntil)
                .reason(reason)
                .build();
    }
}

