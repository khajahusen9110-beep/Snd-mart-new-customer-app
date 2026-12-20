package com.example.data.model

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrderDeliveryByTest {
    private val adapter = Moshi.Builder().build().adapter(Order::class.java)

    @Test fun shopDeliveredOrderIsRecognised() {
        val o = adapter.fromJson("""{"id":"o1","order_number":"SND1","status":"confirmed","delivery_by":"vendor"}""")!!
        assertEquals("vendor", o.deliveryBy)
    }

    @Test fun oldRowsWithoutDeliveryByStayRiderOrders() {
        val o = adapter.fromJson("""{"id":"o1","order_number":"SND1","status":"confirmed"}""")!!
        assertNull(o.deliveryBy)
    }
}
