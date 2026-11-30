package pers.roinflam.kuvalich.mc112.util;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

// 1.12.2 没有 DataFixerUpper，照它的 Either 留业务代码用到的那几个方法
public abstract class Either<L, R> {

    private Either() {
    }

    public static <L, R> Either<L, R> left(L value) {
        return new Left<>(Objects.requireNonNull(value));
    }

    public static <L, R> Either<L, R> right(R value) {
        return new Right<>(Objects.requireNonNull(value));
    }

    public abstract Optional<L> left();

    public abstract Optional<R> right();

    public abstract <T> T map(Function<? super L, ? extends T> l, Function<? super R, ? extends T> r);

    public Either<L, R> ifLeft(Consumer<? super L> consumer) {
        left().ifPresent(consumer);
        return this;
    }

    public Either<L, R> ifRight(Consumer<? super R> consumer) {
        right().ifPresent(consumer);
        return this;
    }

    private static final class Left<L, R> extends Either<L, R> {
        private final L value;

        Left(L value) {
            this.value = value;
        }

        @Override
        public Optional<L> left() {
            return Optional.of(value);
        }

        @Override
        public Optional<R> right() {
            return Optional.empty();
        }

        @Override
        public <T> T map(Function<? super L, ? extends T> l, Function<? super R, ? extends T> r) {
            return l.apply(value);
        }

        @Override
        public String toString() {
            return "Left[" + value + "]";
        }
    }

    private static final class Right<L, R> extends Either<L, R> {
        private final R value;

        Right(R value) {
            this.value = value;
        }

        @Override
        public Optional<L> left() {
            return Optional.empty();
        }

        @Override
        public Optional<R> right() {
            return Optional.of(value);
        }

        @Override
        public <T> T map(Function<? super L, ? extends T> l, Function<? super R, ? extends T> r) {
            return r.apply(value);
        }

        @Override
        public String toString() {
            return "Right[" + value + "]";
        }
    }
}
