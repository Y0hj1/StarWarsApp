package ru.urfu.starwars.feature.profile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.urfu.starwars.feature.profile.domain.model.ProfileFieldError
import ru.urfu.starwars.feature.profile.domain.usecase.ProfileValidator

class ProfileValidatorTest {

    @Test
    fun `valid time passes`() {
        assertNull(ProfileValidator.validateLessonTime("09:30"))
        assertEquals(18 to 30, ProfileValidator.parseTime("18:30"))
    }

    @Test
    fun `empty and invalid time are rejected`() {
        assertEquals(ProfileFieldError.LESSON_TIME_EMPTY, ProfileValidator.validateLessonTime(""))
        assertEquals(ProfileFieldError.LESSON_TIME_INVALID, ProfileValidator.validateLessonTime("25:99"))
        assertEquals(ProfileFieldError.LESSON_TIME_INVALID, ProfileValidator.validateLessonTime("7"))
    }

    @Test
    fun `name and resume url are validated`() {
        assertEquals(ProfileFieldError.NAME_EMPTY, ProfileValidator.validateName("  "))
        assertNull(ProfileValidator.validateName("Luke Skywalker"))
        assertNull(ProfileValidator.validateResumeUrl(""))
        assertNull(ProfileValidator.validateResumeUrl("https://example.com/cv.pdf"))
        assertEquals(ProfileFieldError.RESUME_URL_INVALID, ProfileValidator.validateResumeUrl("example.com"))
    }
}
