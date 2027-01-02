package de.meinstundenplan.app

import de.meinstundenplan.app.data.model.PlanType
import org.junit.Assert.*
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.time.LocalDate

class CatalogParserTest {
    @Test fun readsClassesAndCourseMetadataWithoutLessons() {
        val xml = """<VpMobil><Kl><Kurz>10a</Kurz><Unterricht><Ue><UeNr UeLe="L1" UeGr="G" UeFa="Bio">123</UeNr></Ue></Unterricht></Kl><Kl><Kurz>10b</Kurz></Kl></VpMobil>"""
        val result = PlanClient().parseXml(KXmlParser(), xml, LocalDate.of(2027, 1, 1), PlanType.KLASSEN)
        assertEquals(setOf("10a", "10b"), result.classes.keys)
        assertTrue(result.classes.getValue("10a").lessons.isEmpty())
        val course = result.classes.getValue("10a").courses.single()
        assertEquals("Bio", course.subject)
        assertEquals("L1", course.teacher)
        assertEquals("G", course.group)
        assertEquals("123", course.number)
        assertTrue(result.classes.getValue("10b").courses.isEmpty())
    }
    @Test fun rejectsWrongRootAndDocumentType() {
        val client = PlanClient()
        val date = LocalDate.of(2027, 1, 1)
        listOf("<html><VpMobil/></html>", "<!-- <VpMobil --> <html/>", "<!DOCTYPE VpMobil [<!ENTITY x 'boom'>]><VpMobil>&x;</VpMobil>", "").forEach { xml ->
            assertThrows(Exception::class.java) { client.parseXml(KXmlParser(), xml, date, PlanType.KLASSEN) }
        }
        assertTrue(client.parseXml(KXmlParser(), "<VpMobil/>", date, PlanType.KLASSEN).classes.isEmpty())
    }
    @Test fun detectsChangeAttributesInLessonFields() {
        val xml = """<VpMobil><Kl><Kurz>10a</Kurz><Pl><Std><St>1</St><Fa FaAe="FaGeaendert">Ma</Fa><Le LeAe="LeGeaendert">AB</Le><Ra RaAe="RaGeaendert">101</Ra></Std></Pl></Kl></VpMobil>"""
        val lesson = PlanClient().parseXml(KXmlParser(), xml, LocalDate.of(2027, 1, 1), PlanType.KLASSEN).classes.getValue("10a").lessons.single()
        assertTrue(lesson.subjectChanged)
        assertTrue(lesson.teacherChanged)
        assertTrue(lesson.roomChanged)
    }
    @Test fun parsesWeekOnlyFromTheDatedPlanHeader() {
        val client = PlanClient()
        val date = LocalDate.of(2027, 1, 1)
        fun parse(xml: String) = client.parseXml(KXmlParser(), xml, date, PlanType.KLASSEN)
        assertEquals("3", parse("<VpMobil><Kopf><woche> 3 </woche></Kopf></VpMobil>").weekCode)
        assertEquals("C", parse("<VpMobil><Kopf><woche>C</woche></Kopf></VpMobil>").weekCode)
        assertNull(parse("<VpMobil><woche>A</woche></VpMobil>").weekCode)
        assertNull(parse("<VpMobil><Kopf><woche> </woche></Kopf></VpMobil>").weekCode)
        assertNull(parse("<VpMobil><Kopf/></VpMobil>").weekCode)
    }
}
