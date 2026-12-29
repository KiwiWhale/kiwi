package example

import io.github.kiwiwhale.kiwi.test.botTests
import io.github.kiwiwhale.kiwi.test.shouldReply

// The same kind of test written as blocks instead of a class.
val pingSuite = botTests<ExampleBot>("ping", setup = { features() }) {
    test("answers pong") { slash("ping") shouldReply "pong" }
    test("greets the caller") { slash("hello") shouldReply "tester" }
}
