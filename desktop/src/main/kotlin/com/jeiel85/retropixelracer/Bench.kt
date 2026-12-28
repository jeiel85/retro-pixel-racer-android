package com.jeiel85.retropixelracer

import com.jeiel85.retropixelracer.core.Bot
import com.jeiel85.retropixelracer.core.Garage
import com.jeiel85.retropixelracer.core.Outcome
import com.jeiel85.retropixelracer.core.Phase
import com.jeiel85.retropixelracer.core.Season
import com.jeiel85.retropixelracer.core.Tune
import com.jeiel85.retropixelracer.core.play

/** "bots [round] [level] [ride]": what hands of different skill make of a race, sixty times each. */
fun bench(args: List<String>) {
    val rounds = args.getOrNull(0)?.takeIf { it != "all" }?.let { listOf(it.toInt()) } ?: Season.ROUNDS.indices.toList()
    val level = args.getOrNull(1)?.toInt() ?: 0; val ride = Garage.RIDES[args.getOrNull(2)?.toInt() ?: 0]; val n = 60
    println("round bot       won  podium  rank(median) sector  time  money chain thrown perfect crash | cut wreck done")
    for (round in rounds) for (bot in Bot.entries) {
        val all = (1..n).toList().parallelStream().map { play(bot, round, it * 101 + round, ride, Tune(level, level, level, level)) }.toList()
        fun mid(f: (Outcome) -> Float): Float { val v = all.map(f).sorted(); return v[n / 2] }
        fun part(f: (Outcome) -> Boolean): Int { return all.count(f) * 100 / n }
        println("%5d %-8s %4d%% %5d%%  %6.0f %10.0f %7.0f %5.0f %5.0f %6.0f %6.0f %6.1f | %3d%% %3d%% %3d%%".format(round, bot, part { it.phase == Phase.WON }, part { it.rank <= 3 }, mid { it.rank.toFloat() }, mid { it.sector.toFloat() }, mid { it.time }, mid { it.money.toFloat() }, mid { it.longest.toFloat() }, mid { it.thrown.toFloat() }, mid { it.perfects.toFloat() }, all.map { it.crashes }.average(), part { it.phase == Phase.CUT }, part { it.phase == Phase.WRECK }, part { it.phase == Phase.DONE }))
    }
}

/** "crashes [bot] [round]": how the first ones happened. */
fun crashes(args: List<String>) {
    val bot = com.jeiel85.retropixelracer.core.Bot.valueOf(args.getOrNull(0) ?: "SKILLED"); val round = args.getOrNull(1)?.toInt() ?: 0; val why = HashMap<String, Int>(); var shown = 0
    for (seed in 1..60) {
        val r = com.jeiel85.retropixelracer.core.Race(Season.course(round), Garage.RIDES[0], Tune(), seed * 101 + round); val d = com.jeiel85.retropixelracer.core.Driver(bot, seed * 101 + round); var cool = 9f; var towed = 9f
        while (r.phase <= Phase.PICK) {
            if (r.phase == Phase.PICK) r.take(d.pick(r)); d.drive(r); val x = r.x; val v = r.v; val was = r.tow; val gap = r.gap; val charge = r.charge; if (r.hot) cool = 0f else cool += 1 / 60f; if (was != null) towed = 0f else towed += 1 / 60f; r.step()
            for (e in r.events) if (e is com.jeiel85.retropixelracer.core.Event.Crash) { val c = e.car!!
                val k = (if (cool < 1f) "just after heat" else if (was === c) "tow too long" else if (towed < .8f) "pulled out into" else "ran into") + " " + c.mind; why[k] = (why[k] ?: 0) + 1
                if (shown++ < 14) println("seed %d t %.1f %s: dx %.1f dv %.0f cool %.2f tow %s gap %.1f charge %.2f aim %.1f gas %s c.vx %.1f".format(seed, r.time, k, c.x - x, v - c.v, cool, was === c, gap, charge, r.aim, r.gas, c.vx)) }
            r.events.clear()
        }
    }
    why.entries.sortedByDescending { it.value }.forEach { println("${it.value}  ${it.key}") }
}

/** "trace [bot] [round] [seed]": one race, told. */
fun trace(args: List<String>) {
    val seed = args.getOrNull(2)?.toInt() ?: 5; val bot = com.jeiel85.retropixelracer.core.Bot.valueOf(args.getOrNull(0) ?: "SKILLED")
    val r = com.jeiel85.retropixelracer.core.Race(Season.course(args.getOrNull(1)?.toInt() ?: 0), Garage.RIDES[0], Tune(), seed); val d = com.jeiel85.retropixelracer.core.Driver(bot, seed); var hot = 0; var towing = 0; var lift = 0; var n = 0; var next = 0f
    while (r.phase <= Phase.PICK) {
        if (r.phase == Phase.PICK) r.take(d.pick(r)); d.drive(r); r.step(); n++; if (r.hot) hot++; if (r.tow != null) towing++; if (!r.gas) lift++
        if (r.time >= next && r.phase == Phase.RUN) { next += 1f; println("%4.0f  rank %3d  v %3.0f  x %4.1f  %s charge %.2f gap %4.1f heat %.1f %s".format(r.time, r.rank, r.v, r.x, if (r.gas) "gas " else "lift", r.charge, r.gap, r.heat, r.tow?.mind ?: "")) }
        for (e in r.events) when (e) { is com.jeiel85.retropixelracer.core.Event.Launch -> println("      launch %.2f %s heat %.2f".format(e.charge, if (e.perfect) "PERFECT" else "", r.heat)); is com.jeiel85.retropixelracer.core.Event.Chain -> println("      chain ${e.cars}"); is com.jeiel85.retropixelracer.core.Event.Crash -> println("      CRASH"); is com.jeiel85.retropixelracer.core.Event.Bump -> println("      bump ${e.hard}"); is com.jeiel85.retropixelracer.core.Event.Through -> println("--- through ${e.rank}"); is com.jeiel85.retropixelracer.core.Event.Over -> println("--- ${e.phase} ${e.rank}"); else -> Unit }
        r.events.clear()
    }
    println("hot ${hot * 100 / n}% tow ${towing * 100 / n}% lift ${lift * 100 / n}%")
}
