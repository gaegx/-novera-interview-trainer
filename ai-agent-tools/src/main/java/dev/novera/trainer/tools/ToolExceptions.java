package dev.novera.trainer.tools;

public final class ToolExceptions {
    private ToolExceptions() {
    }

    public static class UnknownToolException extends RuntimeException {
        public UnknownToolException(String name) {
            super(name);
        }
    }

    public static class InvalidToolArgumentsException extends RuntimeException {
        public InvalidToolArgumentsException(String message) {
            super(message);
        }
    }

    public static class ToolTransientException extends RuntimeException {
        public ToolTransientException(String message) {
            super(message);
        }
    }

    public static class MaxStepsExceededException extends RuntimeException {
        public MaxStepsExceededException(int maxSteps) {
            super("max steps " + maxSteps);
        }
    }
}
