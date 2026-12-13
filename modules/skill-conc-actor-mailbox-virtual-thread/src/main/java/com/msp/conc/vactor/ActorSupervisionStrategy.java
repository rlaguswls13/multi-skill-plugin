package com.msp.conc.vactor;

/**
 * Error supervision hook invoked when an actor behavior throws an exception.
 */
@FunctionalInterface
public interface ActorSupervisionStrategy {

    SupervisionDirective onError(String actorName, Object message, Throwable error);

    static ActorSupervisionStrategy resumeAll() {
        return (name, msg, err) -> SupervisionDirective.RESUME;
    }

    static ActorSupervisionStrategy stopOnError() {
        return (name, msg, err) -> SupervisionDirective.STOP;
    }
}
