package io.smallrye.mutiny.vertx.apigenerator.generation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.smallrye.mutiny.vertx.apigenerator.MutinyGenerator;
import io.smallrye.mutiny.vertx.apigenerator.tests.Env;

/**
 * Checks, by running the generated code, that a value typed by a method type variable is wrapped with the
 * {@code TypeArg} of the parameter carrying that variable, as {@code SqlResult.property(PropertyKind<V>)} needs, and that
 * constants of a parameterized Vert.x Gen type carry their type arguments.
 */
public class CarriedTypeArgTest {

    private static Env env;
    private static Class<?> checks;

    @BeforeAll
    static void generate() {
        env = new Env()
                .addJavaCode("org.acme", "Item", """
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
                        """)
                .addJavaCode("org.acme", "Box", """
                        package org.acme;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen
                        public interface Box<T> {
                            T value();

                            @GenIgnore
                            static <T> Box<T> of(T value) {
                                return () -> value;
                            }
                        }
                        """)
                .addJavaCode("org.acme", "Kind", """
                        package org.acme;

                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen
                        public interface Kind<T> {
                            String name();

                            static <T> Kind<T> create(String name, Class<T> type) {
                                return () -> name;
                            }
                        }
                        """)
                .addJavaCode("org.acme", "Kind2", """
                        package org.acme;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen
                        public interface Kind2<A, V> {
                            String name();

                            @GenIgnore
                            static <A, V> Kind2<A, V> create(String name) {
                                return () -> name;
                            }
                        }
                        """)
                .addJavaCode("org.acme", "Source", """
                        package org.acme;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen(concrete = false)
                        public interface Source<T> {
                            String name();

                            @GenIgnore
                            static <T> Source<T> create(String name) {
                                return () -> name;
                            }
                        }
                        """)
                .addJavaCode("org.acme", "Keys", """
                        package org.acme;

                        import java.util.List;
                        import java.util.Map;
                        import java.util.Set;

                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen
                        public interface Keys {
                            Kind<Item> ITEM = Kind.create("item", Item.class);

                            Kind<Long> COUNT = Kind.create("count", Long.class);

                            Kind2<String, Item> SECOND_ITEM = Kind2.create("item");

                            List<Kind<Item>> ITEM_LIST = List.of(ITEM);

                            Set<Kind<Item>> ITEM_SET = Set.of(ITEM);

                            Map<String, Kind<Item>> ITEM_MAP = Map.of("item", ITEM);
                        }
                        """)
                .addJavaCode("org.acme", "Holder", """
                        package org.acme;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.Nullable;
                        import io.vertx.codegen.annotations.VertxGen;
                        import io.vertx.core.Future;

                        @VertxGen
                        public interface Holder<T> {
                            <V> V property(Kind<V> kind);

                            <V> V nullableProperty(@Nullable Kind<V> kind);

                            <V> Future<V> fetch(Kind<V> kind);

                            <V> Box<V> boxed(Kind<V> kind);

                            <V> V second(Kind2<String, V> kind);

                            Box<T> box();

                            <V> V mixed(Box<T> box, Kind<V> kind);

                            <V> V sourcedAndCarried(Source<V> source, Kind<V> kind);

                            static <V> V staticProperty(Kind<V> kind) {
                                return lookup(kind);
                            }

                            @GenIgnore
                            @SuppressWarnings("unchecked")
                            static <V> V lookup(Kind<V> kind) {
                                if (kind == null) {
                                    return null;
                                }
                                return kind.name().equals("item") ? (V) Item.create("property") : (V) Long.valueOf(42);
                            }

                            @GenIgnore
                            static <T> Holder<T> of(T value) {
                                return new Holder<T>() {
                                    public <V> V property(Kind<V> kind) {
                                        return lookup(kind);
                                    }

                                    public <V> V nullableProperty(Kind<V> kind) {
                                        return lookup(kind);
                                    }

                                    public <V> Future<V> fetch(Kind<V> kind) {
                                        return Future.succeededFuture(lookup(kind));
                                    }

                                    public <V> Box<V> boxed(Kind<V> kind) {
                                        return Box.of(lookup(kind));
                                    }

                                    public <V> V second(Kind2<String, V> kind) {
                                        return lookup(() -> kind.name());
                                    }

                                    public Box<T> box() {
                                        return Box.of(value);
                                    }

                                    public <V> V mixed(Box<T> box, Kind<V> kind) {
                                        return lookup(kind);
                                    }

                                    public <V> V sourcedAndCarried(Source<V> source, Kind<V> kind) {
                                        return lookup(kind);
                                    }
                                };
                            }
                        }
                        """)
                .addJavaCode("org.acme", "Parent", """
                        package org.acme;

                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen(concrete = false)
                        public interface Parent<T> {
                            <V> V property(Kind<V> kind);

                            T value();
                        }
                        """)
                .addJavaCode("org.acme", "Child", """
                        package org.acme;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen
                        public interface Child<R> extends Parent<Box<R>> {
                            @GenIgnore
                            static <R> Child<R> of(R value) {
                                return new Child<R>() {
                                    public <V> V property(Kind<V> kind) {
                                        return Holder.lookup(kind);
                                    }

                                    public Box<R> value() {
                                        return Box.of(value);
                                    }
                                };
                            }
                        }
                        """)
                .addJavaCode("org.acme", "Client", """
                        package org.acme;

                        import io.vertx.codegen.annotations.GenIgnore;
                        import io.vertx.codegen.annotations.VertxGen;

                        @VertxGen
                        public interface Client {
                            Holder<Item> items();

                            Holder<String> strings();

                            Child<Item> itemChild();

                            Child<String> stringChild();

                            @GenIgnore
                            static Client create() {
                                return new Client() {
                                    public Holder<Item> items() {
                                        return Holder.of(Item.create("value"));
                                    }

                                    public Holder<String> strings() {
                                        return Holder.of("value");
                                    }

                                    public Child<Item> itemChild() {
                                        return Child.of(Item.create("value"));
                                    }

                                    public Child<String> stringChild() {
                                        return Child.of("value");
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

                import org.acme.mutiny.Holder;
                import org.acme.mutiny.Keys;

                public class Checks {
                    private static final Duration TIMEOUT = Duration.ofSeconds(5);

                    private static org.acme.mutiny.Client client() {
                        return new org.acme.mutiny.Client(Client.create());
                    }

                    private static org.acme.mutiny.Source<org.acme.mutiny.Item> source() {
                        return org.acme.mutiny.Source.newInstance(Source.create("item"));
                    }

                    public static Object genProperty() {
                        return client().strings().property(Keys.ITEM);
                    }

                    public static Object countProperty() {
                        return client().items().property(Keys.COUNT);
                    }

                    public static Object nullableGenProperty() {
                        return client().strings().nullableProperty(Keys.ITEM);
                    }

                    public static Object nullableNullProperty() {
                        return client().strings().nullableProperty(null);
                    }

                    public static Object fetchedGenProperty() {
                        return client().strings().fetch(Keys.ITEM).await().atMost(TIMEOUT);
                    }

                    public static Object boxedGenProperty() {
                        return client().strings().boxed(Keys.ITEM).value();
                    }

                    public static Object secondGenProperty() {
                        return client().strings().second(Keys.SECOND_ITEM);
                    }

                    public static Object mixedGenProperty() {
                        Holder<String> holder = client().strings();
                        return holder.mixed(holder.box(), Keys.ITEM);
                    }

                    public static Object sourcedAndCarriedProperty() {
                        return client().strings().sourcedAndCarried(source(), Keys.ITEM);
                    }

                    public static Object inheritedGenProperty() {
                        return client().stringChild().property(Keys.ITEM);
                    }

                    public static Object inheritedValue() {
                        return client().itemChild().value().value();
                    }

                    public static Object staticGenProperty() {
                        return Holder.staticProperty(Keys.ITEM);
                    }

                    public static Object listConstantProperty() {
                        return client().strings().property(Keys.ITEM_LIST.get(0));
                    }

                    public static Object setConstantProperty() {
                        return client().strings().property(Keys.ITEM_SET.iterator().next());
                    }

                    public static Object mapConstantProperty() {
                        return client().strings().property(Keys.ITEM_MAP.get("item"));
                    }
                }
                """);
        env.compile();
        checks = env.getClass("org.acme.Checks");
    }

    @Test
    void genPropertyOnHolderOfPlainType() {
        assertThat(check("genProperty")).isInstanceOf(mutinyItem());
    }

    @Test
    void plainPropertyOnHolderOfGenType() {
        assertThat(check("countProperty")).isEqualTo(42L);
    }

    @Test
    void nullableCarrier() {
        assertThat(check("nullableGenProperty")).isInstanceOf(mutinyItem());
        assertThat(check("nullableNullProperty")).isNull();
    }

    @Test
    void uniOfCarriedTypeVariable() {
        assertThat(check("fetchedGenProperty")).isInstanceOf(mutinyItem());
    }

    @Test
    void returnedShimWithCarriedTypeVariable() {
        assertThat(check("boxedGenProperty")).isInstanceOf(mutinyItem());
    }

    @Test
    void carriedTypeVariableAtSecondPosition() {
        assertThat(check("secondGenProperty")).isInstanceOf(mutinyItem());
    }

    @Test
    void parameterWithoutTheTypeVariableIsNotTheCarrier() {
        assertThat(check("mixedGenProperty")).isInstanceOf(mutinyItem());
    }

    @Test
    void nonConcreteParameterIsNotTheCarrier() {
        assertThat(check("sourcedAndCarriedProperty")).isInstanceOf(mutinyItem());
    }

    @Test
    void inheritedMethods() {
        assertThat(check("inheritedGenProperty")).isInstanceOf(mutinyItem());
        assertThat(check("inheritedValue")).isInstanceOf(mutinyItem());
    }

    @Test
    void staticMethodWithCarriedTypeVariable() {
        assertThat(check("staticGenProperty")).isInstanceOf(mutinyItem());
    }

    @Test
    void collectionConstantsOfParameterizedGenType() {
        assertThat(check("listConstantProperty")).isInstanceOf(mutinyItem());
        assertThat(check("setConstantProperty")).isInstanceOf(mutinyItem());
        assertThat(check("mapConstantProperty")).isInstanceOf(mutinyItem());
    }

    private static Object check(String name) {
        return env.invoke(checks, name);
    }

    private static Class<?> mutinyItem() {
        return env.getClass("org.acme.mutiny.Item");
    }
}
