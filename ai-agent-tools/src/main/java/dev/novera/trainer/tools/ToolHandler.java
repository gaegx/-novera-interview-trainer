package dev.novera.trainer.tools;

import java.util.Map;

@FunctionalInterface
public interface ToolHandler {
    Object invoke(Map<String, Object> args);
}
