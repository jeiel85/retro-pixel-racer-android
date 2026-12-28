package com.jeiel85.retropixelracer.shop

import android.app.Activity
import com.badlogic.gdx.Gdx
import com.jeiel85.retropixelracer.view.Trade

/** The ads and the shop as the game sees them. The game runs on a thread of its own: what it asks is done on the main one, and answers are handed back to the game's. */
class Counter(private val activity: Activity, private val shop: PlayShop, private val ads: PlayAds) : Trade {
    init { ads.start() }
    override val free get() = shop.free
    override val ready get() = ads.hasGift
    private fun main(what: () -> Unit) = activity.runOnUiThread(what)
    override fun watch(then: (Boolean) -> Unit) = main { ads.watch { got -> Gdx.app.postRunnable { then(got) } } }
    override fun finished() = main { ads.finished() }
    override fun between(then: () -> Unit) = main { ads.between { Gdx.app.postRunnable(then) } }
    override val price get() = (shop.offer as? Offer.Open)?.price.orEmpty()
    override fun buy() = main { shop.buy(activity) }
    override fun restore() = main { shop.ask() }
}
