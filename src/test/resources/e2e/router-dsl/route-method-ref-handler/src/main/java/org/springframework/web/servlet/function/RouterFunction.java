package org.springframework.web.servlet.function;

import java.util.Optional;

/** Fixture-declared stub at the canonical Spring FQN (no runtime vendored). */
@FunctionalInterface
public interface RouterFunction<T> {
  Optional<HandlerFunction<T>> route(ServerRequest request);
}
