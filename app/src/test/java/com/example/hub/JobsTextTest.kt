package com.example.hub

import com.example.data.repository.MarketCategory
import com.example.ui.screens.market.isOfficialLink
import com.example.ui.screens.market.parseVoiceJob
import com.example.ui.screens.market.shortJobName
import org.junit.Assert.*
import org.junit.Test

/** Rules behind the new Jobs section: reading a spoken job post, and which links count as official. No screen, no server. */
class JobsTextTest {
    private val local = listOf(
        MarketCategory("job_local_construction", "jobs", "Construction & Mason Helper", "job", 0.0),
        MarketCategory("job_local_farm", "jobs", "Farm Work", "job", 0.0),
        MarketCategory("job_local_other", "jobs", "Other Daily Work", "job", 0.0),
    )

    @Test fun kannadaPostWithWardNumber() {
        val d = parseVoiceJob("Naale ibbaru kooli beku gaare kelasa, dina 700 rupayi, Ward 12", local)
        assertEquals("job_local_construction", d.categoryId)
        assertEquals("2", d.values["people_needed"]) // not 12: that is the ward
        assertEquals("700", d.price)
        assertEquals("day", d.period)
        assertEquals("Tomorrow", d.values["start_when"])
        assertEquals("Construction, 2 people", d.title)
    }

    @Test fun countedNumberWins() {
        val d = parseVoiceJob("Need 6 people for farm work today, 500 per day", local)
        assertEquals("job_local_farm", d.categoryId)
        assertEquals("6", d.values["people_needed"])
        assertEquals("500", d.price)
        assertEquals("Today", d.values["start_when"])
    }

    @Test fun houseNumberIsNotPeople() {
        val d = parseVoiceJob("house no 45 cleaning work 400", local)
        assertNull(d.values["people_needed"])
        assertEquals("400", d.price)
    }

    @Test fun unknownWorkGoesToOther() {
        val d = parseVoiceJob("someone needed", local)
        assertEquals("job_local_other", d.categoryId)
        assertEquals("Daily work", d.title)
        assertNull(d.price)
    }

    @Test fun officialLinks() {
        assertTrue(isOfficialLink("https://kpsc.kar.nic.in/notification"))
        assertTrue(isOfficialLink("https://ssc.gov.in"))
        assertTrue(isOfficialLink("https://www.ibps.in/crp"))
        assertTrue(isOfficialLink("https://sbi.co.in/web/careers"))
        assertFalse(isOfficialLink("http://ssc.gov.in")) // not https
        assertFalse(isOfficialLink("https://ssc.gov.in.jobs-alert.com/apply"))
        assertFalse(isOfficialLink("https://fakegov.in/apply"))
        assertFalse(isOfficialLink("https://notibps.in"))
        assertFalse(isOfficialLink("https://user@evil.com/ssc.gov.in"))
    }

    @Test fun shortNames() {
        assertEquals("Construction", shortJobName("Construction & Mason Helper"))
        assertEquals("Farm Work", shortJobName("Farm Work"))
    }
}
