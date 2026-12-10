package de.kirchrath.andy.ask.inbound;

/** An earlier message of the conversation, as it goes along with a question. */
public record AskTurn(boolean fromMember, String text) {
}
