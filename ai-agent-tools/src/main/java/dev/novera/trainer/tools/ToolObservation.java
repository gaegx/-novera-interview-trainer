package dev.novera.trainer.tools;

public record ToolObservation(boolean ok, String body) {
    public String render() {
        return (ok ? "ok:" : "error:") + body;
    }
}
