package com.vxmad.transport.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AppVersionTest {
    @Test
    fun `a tagged commit has the version of its tag`() {
        assertEquals(AppVersion(10203, "1.2.3"), AppVersion.fromGitDescribe("v1.2.3-0-gabc1234"))
    }

    @Test
    fun `a commit after a tag adds its distance and hash to the name`() {
        assertEquals(AppVersion(10203, "1.2.3-4-gabc1234"), AppVersion.fromGitDescribe("v1.2.3-4-gabc1234"))
    }

    @Test
    fun `without tags the code is 1`() {
        assertEquals(AppVersion(1, "0.0.0-gabc1234"), AppVersion.fromGitDescribe("abc1234"))
    }

    @Test
    fun `the code is never 0, which Android rejects`() {
        assertEquals(1, AppVersion.fromGitDescribe("v0.0.0-0-gabc1234").code)
    }

    @Test
    fun `a tag that is not a three-part version is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { AppVersion.fromGitDescribe("v1.2-0-gabc1234") }
    }

    @Test
    fun `a part that would make codes collide is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { AppVersion.fromGitDescribe("v1.100.0-0-gabc1234") }
    }
}
