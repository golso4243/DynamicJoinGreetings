package com.swornhero.dynamicjoingreetings.greeting;

import com.swornhero.dynamicjoingreetings.theme.NextThemeCalculator;

import java.time.Clock;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

public final class GreetingRuntime {
    private static GreetingResolver resolver = createDefault();

    private GreetingRuntime() {
    }

    public static GreetingResolver resolver() {
        return resolver;
    }

    public static void replaceForTests(GreetingResolver replacement) {
        resolver = replacement;
    }

    public static void reset() {
        resolver = createDefault();
    }

    private static GreetingResolver createDefault() {
        return new GreetingResolver(
                Clock.systemUTC(),
                new Random() {
                    @Override
                    public double nextDouble() {
                        return ThreadLocalRandom.current().nextDouble();
                    }
                },
                new NextThemeCalculator()
        );
    }
}
