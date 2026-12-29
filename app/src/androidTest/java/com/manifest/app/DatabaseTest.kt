package com.manifest.app

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.manifest.app.data.GoalAction
import com.manifest.app.data.ManifestDb
import com.manifest.app.data.ManifestationGoal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    @Test
    fun deletingGoalRemovesItsActions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ManifestDb::class.java).build()
        val id = db.goals().insert(ManifestationGoal(title = "Test"))
        db.goals().upsertAction(GoalAction(goalId = id, title = "Step"))
        assertEquals(1, db.goals().actions(id).first().size)
        db.goals().delete(db.goals().get(id)!!)
        assertEquals(0, db.goals().actions(id).first().size)
        db.close()
    }
}
