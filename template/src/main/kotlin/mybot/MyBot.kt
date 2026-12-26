package mybot

import io.github.kiwiwhale.kiwi.KiwiApplication
import io.github.kiwiwhale.kiwi.kiwi

@KiwiApplication
class MyBot

fun main() {
    kiwi<MyBot>()
}
