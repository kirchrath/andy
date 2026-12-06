package de.kirchrath.andy.fixture.boundary.gamma;

import de.kirchrath.andy.fixture.boundary.alpha.internal.AlphaService;

public class Gamma {

    public String call(AlphaService service) {
        return service.create().name();
    }
}
