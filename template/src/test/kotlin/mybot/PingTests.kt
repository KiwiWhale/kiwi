package mybot

import io.github.kiwiwhale.kiwi.test.botTests
import io.github.kiwiwhale.kiwi.test.shouldReply

// The same kind of test written as blocks instead of a class.
val pingTests = botTests<MyBot>("ping") {
    test("answers pong") { slash("ping") shouldReply "pong" }
}
