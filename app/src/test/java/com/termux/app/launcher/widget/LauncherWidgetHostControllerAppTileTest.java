package com.termux.app.launcher.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.os.Build;

import com.termux.app.launcher.model.AppRef;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/** Tiles through the host controller: one durable write in, one record removal out. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.S, application = Application.class)
public class LauncherWidgetHostControllerAppTileTest {
    private static final AppRef EXAMPLE = new AppRef("org.example", ".Main");

    private static LauncherWidgetHostController controller(Activity activity,
                                                           LauncherWidgetRepository repository,
                                                           WidgetTestFixtures.Platform platform) {
        return new LauncherWidgetHostController(activity, repository, platform);
    }

    @Test public void addingATileIsReadyAtOnceAndNotifies() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LauncherWidgetRepository repository = WidgetTestFixtures.repository();
        LauncherWidgetHostController controller = controller(activity, repository,
            new WidgetTestFixtures.Platform(activity));
        List<LauncherWidgetHostController.AddResult> seen = new ArrayList<>();
        controller.setListener(seen::add);

        LauncherWidgetHostController.AddResult result = controller.addAppTile(EXAMPLE, "Example",
            new WidgetCellRect(1, 0, 2, 1), 0, repository.revision());

        assertEquals(LauncherWidgetHostController.AddResult.READY, result);
        assertEquals(java.util.Collections.singletonList(
            LauncherWidgetHostController.AddResult.READY), seen);
        LauncherWidgetRecord record = repository.get(-1);
        assertNotNull(record);
        assertTrue(record.isAppTile());
        assertEquals("org.example/.Main", record.appTileRef);
        assertEquals("Example", record.tileLabel());
        assertEquals(new WidgetCellRect(1, 0, 2, 1), record.cell);
    }

    @Test public void addingATileOnAnOccupiedCellIsNoSpace() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LauncherWidgetRepository repository = WidgetTestFixtures.repository();
        LauncherWidgetHostController controller = controller(activity, repository,
            new WidgetTestFixtures.Platform(activity));
        assertEquals(LauncherWidgetHostController.AddResult.READY, controller.addAppTile(EXAMPLE,
            "Example", new WidgetCellRect(0, 0, 1, 1), 0, repository.revision()));
        assertEquals(LauncherWidgetHostController.AddResult.NO_SPACE,
            controller.addAppTile(new AppRef("org.other", ".Home"), "Other",
                new WidgetCellRect(0, 0, 1, 1), 0, repository.revision()));
        assertEquals(1, repository.records().size());
    }

    @Test public void removingATileDeletesNoPlatformId() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LauncherWidgetRepository repository = WidgetTestFixtures.repository();
        WidgetTestFixtures.Platform platform = new WidgetTestFixtures.Platform(activity);
        LauncherWidgetHostController controller = controller(activity, repository, platform);
        controller.addAppTile(EXAMPLE, "Example", new WidgetCellRect(0, 0, 1, 1), 0,
            repository.revision());

        assertEquals(LauncherWidgetHostController.AddResult.REMOVED,
            controller.removeWidget(-1));
        assertNull(repository.get(-1));
        assertTrue(platform.deleted.isEmpty());
    }

    @Test public void aWallOfOnlyTilesIsNeverLostToReconciliation() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LauncherWidgetRepository repository = WidgetTestFixtures.repository();
        WidgetTestFixtures.Platform platform = new WidgetTestFixtures.Platform(activity);
        LauncherWidgetHostController controller = controller(activity, repository, platform);
        controller.addAppTile(EXAMPLE, "Example", new WidgetCellRect(0, 0, 1, 1), 0,
            repository.revision());

        // The host owns no IDs at all: app widgets would read as a lost wall, tiles must not.
        controller.onStart();
        assertNotNull(repository.get(-1));
        assertEquals(0, platform.allocations);
    }

    @Test public void tilesHaveNoSettingsAndReportNoSize() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LauncherWidgetRepository repository = WidgetTestFixtures.repository();
        LauncherWidgetHostController controller = controller(activity, repository,
            new WidgetTestFixtures.Platform(activity));
        controller.addAppTile(EXAMPLE, "Example", new WidgetCellRect(0, 0, 1, 1), 0,
            repository.revision());

        assertFalse(controller.canReconfigure(-1));
        assertFalse(controller.onHostSizeCommitted(-1, 100, 100, 0));
        assertNull(controller.createHostView(-1));
    }
}
