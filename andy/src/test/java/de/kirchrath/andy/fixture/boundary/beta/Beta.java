package de.kirchrath.andy.fixture.boundary.beta;

import de.kirchrath.andy.fixture.boundary.alpha.api.AlphaEvent;

public class Beta {

    public String handle(AlphaEvent event) {
        return event.name();
    }
}
