package io.smallrye.mutiny.vertx.apigenerator.generation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.smallrye.mutiny.vertx.apigenerator.MutinyGenerator;
import io.smallrye.mutiny.vertx.apigenerator.tests.Env;

/**
 * Checks, by running the generated code, that the {@code TypeArg} given to a returned or handled shim matches the
 * type arguments of that shim, whether they are Vert.x Gen types, class type variables or method type variables.
 */
public class TypeArgPropagationTest {

    private static final String ITEM = """
            package org.acme;

            import io.vertx.codegen.annotations.GenIgnore;
            import io.vertx.codegen.annotations.VertxGen;

            @VertxGen
            public interface Item {
                String name();

                @GenIgnore
                static Item create(String name) {
                    return () -> name;
                }
            }
            """;

    private static Env env;
    private static Class<?> checks;

    @BeforeAll
    static void generate() {
        env = new Env()
                .addJavaCode("org.acme", "Item", ITEM)
                .addJavaCode("org.acme", "Box", """
                        package org.acme;

                        import java.util.stream.Stream;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.Nullable;
                        import io.vertx.codegen.annotations.VertxGen;
                        import io.vertx.core.Future;
                        import io.vertx.core.Handler;

                        @VertxGen
                        public interface Box<T> {
                            T value();

                            <T> T other(Class<T> type);

                            <U> Pair<T, U> zip(U other);

                            void handler(Handler<T> handler);

                            boolean nullableHandler(@Nullable Handler<T> handler);

                            void consume(Handler<Box<T>> handler);

                            <T> void consumeOther(Class<T> type, Handler<Box<T>> handler);

                            Future<T> future();

                            static <T> Future<T> futureStatic(Class<T> type) {
                                return Future.succeededFuture(type.cast("static"));
                            }

                            @GenIgnore(GenIgnore.PERMITTED_TYPE)
                            default Stream<T> stream() {
                                return Stream.of(value());
                            }

                            @GenIgnore
                            static <T> Box<T> of(T value) {
                                return new Box<T>() {
                                    public T value() {
                                        return value;
                                    }

                                    public <U> U other(Class<U> type) {
                                        return type.cast("other");
                                    }

                                    public <U> Pair<T, U> zip(U other) {
                                        return Pair.of(value, other);
                                    }

                                    public void handler(Handler<T> handler) {
                                        handler.handle(value);
                                    }

                                    public boolean nullableHandler(Handler<T> handler) {
                                        if (handler == null) {
                                            return false;
                                        }
                                        handler.handle(value);
                                        return true;
                                    }

                                    public void consume(Handler<Box<T>> handler) {
                                        handler.handle(this);
                                    }

                                    public <U> void consumeOther(Class<U> type, Handler<Box<U>> handler) {
                                        handler.handle(Box.of(type.cast("other")));
                                    }

                                    public Future<T> future() {
                                        return Future.succeededFuture(value);
                                    }
                                };
                            }
                        }
                        """)
                .addJavaCode("org.acme", "Pair", """
                        package org.acme;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen
                        public interface Pair<K, V> {
                            K key();

                            V value();

                            @GenIgnore
                            static <K, V> Pair<K, V> of(K key, V value) {
                                return new Pair<K, V>() {
                                    public K key() {
                                        return key;
                                    }

                                    public V value() {
                                        return value;
                                    }
                                };
                            }
                        }
                        """)
                .addJavaCode("org.acme", "Query", """
                        package org.acme;

                        import java.util.function.Function;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen
                        public interface Query<T> {
                            T execute();

                            <U> Query<Box<U>> mapping(Function<Item, U> mapper);

                            @GenIgnore
                            static Query<Box<Item>> of(String name) {
                                return new Query<Box<Item>>() {
                                    public Box<Item> execute() {
                                        return Box.of(Item.create(name));
                                    }

                                    public <U> Query<Box<U>> mapping(Function<Item, U> mapper) {
                                        return new Query<Box<U>>() {
                                            public Box<U> execute() {
                                                return Box.of(mapper.apply(Item.create(name)));
                                            }

                                            public <W> Query<Box<W>> mapping(Function<Item, W> other) {
                                                throw new UnsupportedOperationException();
                                            }
                                        };
                                    }
                                };
                            }
                        }
                        """)
                .addJavaCode("org.acme", "Client", """
                        package org.acme;

                        import java.util.function.Consumer;
                        import java.util.function.Function;
                        import java.util.stream.Stream;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.Nullable;
                        import io.vertx.codegen.annotations.VertxGen;
                        import io.vertx.core.Future;
                        import io.vertx.core.Handler;

                        @VertxGen
                        public interface Client {
                            Query<Box<Item>> query(String name);

                            @GenIgnore(GenIgnore.PERMITTED_TYPE)
                            static Stream<Item> items(String name) {
                                return Stream.of(Item.create(name));
                            }

                            Future<Box<Item>> fetch(String name);

                            boolean consumeNullable(String name, @Nullable Handler<Box<Item>> handler);

                            void accept(String name, Consumer<Box<Item>> consumer);

                            String describe(String name, Function<Box<Item>, String> function);

                            Box<Item> transform(String name, Function<Box<Item>, Box<Item>> function);

                            void process(String name, Function<Box<Item>, Future<?>> processor);

                            static Query<Box<Item>> staticQuery(String name) {
                                return Query.of(name);
                            }

                            @GenIgnore
                            static Client create() {
                                return new Client() {
                                    public Query<Box<Item>> query(String name) {
                                        return Query.of(name);
                                    }

                                    public Future<Box<Item>> fetch(String name) {
                                        return Future.succeededFuture(Box.of(Item.create(name)));
                                    }

                                    public boolean consumeNullable(String name, Handler<Box<Item>> handler) {
                                        if (handler == null) {
                                            return false;
                                        }
                                        handler.handle(Box.of(Item.create(name)));
                                        return true;
                                    }

                                    public void accept(String name, Consumer<Box<Item>> consumer) {
                                        consumer.accept(Box.of(Item.create(name)));
                                    }

                                    public String describe(String name, Function<Box<Item>, String> function) {
                                        return function.apply(Box.of(Item.create(name)));
                                    }

                                    public Box<Item> transform(String name, Function<Box<Item>, Box<Item>> function) {
                                        return function.apply(Box.of(Item.create(name)));
                                    }

                                    public void process(String name, Function<Box<Item>, Future<?>> processor) {
                                        processor.apply(Box.of(Item.create(name)));
                                    }
                                };
                            }
                        }
                        """)
                .addModuleGen("org.acme", "test");

        MutinyGenerator generator = new MutinyGenerator(env.root());
        env.addOutputs(generator.generate());
        env.addJavaCode("org.acme", "Checks", """
                package org.acme;

                import java.time.Duration;
                import java.util.concurrent.atomic.AtomicReference;

                import io.smallrye.mutiny.Uni;

                public class Checks {
                    private static final Duration TIMEOUT = Duration.ofSeconds(5);

                    private static org.acme.mutiny.Client client() {
                        return new org.acme.mutiny.Client(Client.create());
                    }

                    public static Object mappedValue() {
                        return client().query("a").mapping(item -> item.name().toUpperCase()).execute().value();
                    }

                    public static Object mappedToShimValue() {
                        return client().query("a").mapping(item -> item).execute().value();
                    }

                    public static Object shadowingProperty() {
                        return client().query("a").execute().other(String.class);
                    }

                    public static Object streamedValue() {
                        return client().query("a").execute().stream().findFirst().orElseThrow();
                    }

                    public static Object zippedKey() {
                        return client().query("a").execute().zip("b").key();
                    }

                    public static Object zippedValue() {
                        return client().query("a").execute().zip("b").value();
                    }

                    public static Object streamedItem() {
                        return org.acme.mutiny.Client.items("a").findFirst().orElseThrow();
                    }

                    public static Object staticQueryValue() {
                        org.acme.mutiny.Box<org.acme.mutiny.Item> box = org.acme.mutiny.Client.staticQuery("a").execute();
                        return box.value();
                    }

                    public static Object fetchedValue() {
                        org.acme.mutiny.Box<org.acme.mutiny.Item> box = client().fetch("a").await().atMost(TIMEOUT);
                        return box.value();
                    }

                    public static Object nullableHandledValue() {
                        AtomicReference<Object> value = new AtomicReference<>();
                        client().consumeNullable("a", box -> value.set(box.value()));
                        return value.get();
                    }

                    public static Object nullHandlerConsumed() {
                        return client().consumeNullable("a", null);
                    }

                    public static Object acceptedValue() {
                        AtomicReference<Object> value = new AtomicReference<>();
                        client().accept("a", box -> value.set(box.value()));
                        return value.get();
                    }

                    public static Object describedValue() {
                        AtomicReference<Object> value = new AtomicReference<>();
                        client().describe("a", box -> {
                            value.set(box.value());
                            return "described";
                        });
                        return value.get();
                    }

                    public static Object transformedValue() {
                        AtomicReference<Object> value = new AtomicReference<>();
                        client().transform("a", box -> {
                            value.set(box.value());
                            return box;
                        });
                        return value.get();
                    }

                    public static Object processedValue() {
                        AtomicReference<Object> value = new AtomicReference<>();
                        client().process("a", box -> {
                            value.set(box.value());
                            return Uni.createFrom().voidItem();
                        });
                        return value.get();
                    }

                    public static Object handledRow() {
                        AtomicReference<Object> value = new AtomicReference<>();
                        client().query("a").execute().handler(row -> value.set(row));
                        return value.get();
                    }

                    public static Object nullableHandledRow() {
                        AtomicReference<Object> value = new AtomicReference<>();
                        client().query("a").execute().nullableHandler(row -> value.set(row));
                        return value.get();
                    }

                    public static Object nullRowHandlerConsumed() {
                        return client().query("a").execute().nullableHandler(null);
                    }

                    public static Object handledBoxValue() {
                        AtomicReference<Object> value = new AtomicReference<>();
                        client().query("a").execute().consume(box -> value.set(box.value()));
                        return value.get();
                    }

                    public static Object handledShadowingValue() {
                        AtomicReference<Object> value = new AtomicReference<>();
                        client().query("a").execute().consumeOther(String.class, box -> value.set(box.value()));
                        return value.get();
                    }

                    public static Object futureValue() {
                        return client().query("a").execute().future().await().atMost(TIMEOUT);
                    }

                    public static Object futureStaticValue() {
                        return org.acme.mutiny.Box.futureStatic(String.class).await().atMost(TIMEOUT);
                    }

                    public static Object unwrappedItem() {
                        org.acme.mutiny.Box<org.acme.mutiny.Item> box = client().fetch("a").await().atMost(TIMEOUT);
                        return box.__typeArg_0.<Object> unwrap(new org.acme.mutiny.Item(Item.create("a")));
                    }
                }
                """);
        env.compile();
        checks = env.getClass("org.acme.Checks");
    }

    @Test
    void returnedShimWithMethodTypeVariableArgument() {
        assertThat(check("mappedValue")).isEqualTo("A");
        assertThat(check("mappedToShimValue")).isInstanceOf(mutinyItem());
    }

    @Test
    void methodTypeVariableShadowingClassTypeVariable() {
        assertThat(check("shadowingProperty")).isEqualTo("other");
    }

    @Test
    void streamOfClassTypeVariable() {
        assertThat(check("streamedValue")).isInstanceOf(mutinyItem());
    }

    @Test
    void genericMethodReturningShimWithClassTypeVariable() {
        assertThat(check("zippedKey")).isInstanceOf(mutinyItem());
        assertThat(check("zippedValue")).isEqualTo("b");
    }

    @Test
    void staticMethodReturningStreamOfVertxGenType() {
        assertThat(check("streamedItem")).isInstanceOf(mutinyItem());
    }

    @Test
    void staticMethodReturningShimWithVertxGenTypeArgument() {
        assertThat(check("staticQueryValue")).isInstanceOf(mutinyItem());
    }

    @Test
    void uniOfShimWithVertxGenTypeArgument() {
        assertThat(check("fetchedValue")).isInstanceOf(mutinyItem());
    }

    @Test
    void nullableHandlerOfShimWithVertxGenTypeArgument() {
        assertThat(check("nullableHandledValue")).isInstanceOf(mutinyItem());
        assertThat(check("nullHandlerConsumed")).isEqualTo(false);
    }

    @Test
    void consumerOfShimWithVertxGenTypeArgument() {
        assertThat(check("acceptedValue")).isInstanceOf(mutinyItem());
    }

    @Test
    void functionOfShimWithVertxGenTypeArgument() {
        assertThat(check("describedValue")).isInstanceOf(mutinyItem());
        assertThat(check("transformedValue")).isInstanceOf(mutinyItem());
        assertThat(check("processedValue")).isInstanceOf(mutinyItem());
    }

    @Test
    void handlerOfClassTypeVariable() {
        assertThat(check("handledRow")).isInstanceOf(mutinyItem());
    }

    @Test
    void nullableHandlerOfClassTypeVariable() {
        assertThat(check("nullableHandledRow")).isInstanceOf(mutinyItem());
        assertThat(check("nullRowHandlerConsumed")).isEqualTo(false);
    }

    @Test
    void handlerOfShimWithClassTypeVariableArgument() {
        assertThat(check("handledBoxValue")).isInstanceOf(mutinyItem());
    }

    @Test
    void handlerOfShimWithShadowingMethodTypeVariable() {
        assertThat(check("handledShadowingValue")).isEqualTo("other");
    }

    @Test
    void uniOfClassTypeVariable() {
        assertThat(check("futureValue")).isInstanceOf(mutinyItem());
    }

    @Test
    void uniOfMethodTypeVariableInStaticMethod() {
        assertThat(check("futureStaticValue")).isEqualTo("static");
    }

    @Test
    void typeArgUnwrapsShim() {
        assertThat(check("unwrappedItem")).isInstanceOf(env.getClass("org.acme.Item"));
    }

    private static Object check(String name) {
        return env.invoke(checks, name);
    }

    private static Class<?> mutinyItem() {
        return env.getClass("org.acme.mutiny.Item");
    }
}
