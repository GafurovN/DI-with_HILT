package uz.ttpu.hiltnotes.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarTest {
    @Test fun hardCarStartsWithItsOwnPetrolEngine() {
        // There is no constructor or setter for supplying a broken engine.
        assertTrue(HardCar().start())
    }

    @Test fun carReportsFailureFromABrokenEngine() {
        val broken = Engine { false }
        assertFalse(Car(broken).start())
    }
}
