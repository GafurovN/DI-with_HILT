package uz.ttpu.hiltnotes.core

fun interface Engine {
    fun start(): Boolean
}

class PetrolEngine : Engine {
    override fun start() = true
}

class HardCar {
    private val engine = PetrolEngine()
    fun start() = engine.start()
}

class Car(private val engine: Engine) {
    fun start() = engine.start()
}
