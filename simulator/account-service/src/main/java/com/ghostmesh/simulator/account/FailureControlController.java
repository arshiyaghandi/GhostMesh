package com.ghostmesh.simulator.account;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/simulator/failures")
@ConditionalOnProperty(name = "ghostmesh.simulator.failure-controls-enabled", havingValue = "true")
public class FailureControlController {

    private final FailureState state;

    public FailureControlController(FailureState state) {
        this.state = state;
    }

    @GetMapping
    public FailureState.Config current() {
        return state.get();
    }

    @PostMapping
    public FailureState.Config configure(@RequestBody FailureState.Config config) {
        return state.update(config);
    }

    @PostMapping("/reset")
    public FailureState.Config reset() {
        return state.reset();
    }
}
