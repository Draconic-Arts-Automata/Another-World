package nz.co.draconicartsautomata.tensura_anotherworld.summons.client;

import nz.co.draconicartsautomata.tensura_anotherworld.summons.network.CallPayloads;

/** The client's half of the summons. */
public final class SummonsClient {
    public SummonsClient() {
        CallPayloads.open = CallScreen::open;
    }
}
