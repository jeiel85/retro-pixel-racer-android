package com.jeiel85.retropixelracer

fun main(args: Array<String>) {
    if (args.isNotEmpty() && args[0] == "bots") { bench(args.drop(1)); return }
    if (args.isNotEmpty() && args[0] == "trace") { trace(args.drop(1)); return }
    if (args.isNotEmpty() && args[0] == "crashes") { crashes(args.drop(1)); return }
}
