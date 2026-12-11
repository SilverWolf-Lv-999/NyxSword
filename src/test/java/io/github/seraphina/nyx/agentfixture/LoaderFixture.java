package io.github.seraphina.nyx.agentfixture;

public final class LoaderFixture {
    static {
        System.setProperty("nyx.fixture.initialized", "true");
    }
}
