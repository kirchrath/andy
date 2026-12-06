package de.kirchrath.andy.fixture.boundary.alpha.internal;

import de.kirchrath.andy.fixture.boundary.alpha.api.AlphaEvent;

public class AlphaService {

    public AlphaEvent create() {
        return new AlphaEvent("alpha");
    }
}
