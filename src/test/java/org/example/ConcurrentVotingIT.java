package org.example;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.HarMode;
import in.virit.mopo.Mopo;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Integration test to reproduce timing issues during concurrent voting.
 * Tests the scenario where a presenter starts voting and multiple concurrent viewers vote simultaneously.
 */
public class ConcurrentVotingIT {

    private static final String BASE_URL = System.getProperty("test.url", "http://zero3.local:8080");
    private static final Random random = new Random();
    public static int users = 20;
    private static final int DEFAULT_VIEWER_COUNT = users;
    private static final int VIEWER_COUNT = Integer.parseInt(System.getProperty("viewer.count", String.valueOf(DEFAULT_VIEWER_COUNT)));
    Executor executor = Executors.newFixedThreadPool(users);

    @Test
    void testConcurrentVoting() throws Exception {
        System.out.println("Starting concurrent voting test with " + VIEWER_COUNT + " viewers");

        List<CompletableFuture<Void>> voterFutures = new ArrayList<>();

        for (int i = 0; i < VIEWER_COUNT; i++) {

            int finalI = i;
            CompletableFuture<Void> voterFuture = CompletableFuture.runAsync(() -> {
                // Stagger the viewer starts slightly
                try {
                    Thread.sleep(random.nextInt(50) + 100);
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
                com.microsoft.playwright.Playwright pw = Playwright.create();
                boolean headless = finalI%10 != 0;
                Browser b = pw.chromium().launch(new BrowserType.LaunchOptions()
                        .setHeadless(headless)
                );
                Browser.NewContextOptions newContextOptions = new Browser.NewContextOptions();
                newContextOptions.setIgnoreHTTPSErrors(true);
                newContextOptions.setRecordHarMode(HarMode.FULL);
                newContextOptions.setRecordHarPath(Path.of("./network" + finalI + ".har"));
                BrowserContext viewerContext = b.newContext(newContextOptions);
                Page viewerPage = viewerContext.newPage();

                try {
                    simulateViewer(viewerContext, viewerPage, finalI);
                } catch (Throwable e) {
                    System.err.println("Error " + e.getMessage());
                    viewerPage.screenshot(new Page.ScreenshotOptions()
                            .setPath(Paths.get("./screenshot" + finalI + "-ERROR.png")));
                }
                pw.close();
            }, executor).exceptionally(ex -> {
                System.err.println("Error " + ex.getMessage());
                return null;
            });
            voterFutures.add(voterFuture);
        }


        CompletableFuture.allOf(voterFutures.toArray(new CompletableFuture[0]))
                .get(30, TimeUnit.SECONDS);

        System.out.println("All votes cast");
    }

    /**
     * Simulates a viewer who votes on random taglines
     */
    private void simulateViewer(BrowserContext viewerContext, Page viewerPage, int viewerId) {
        System.out.println("Viewer " + viewerId + " starting voting...");

        Mopo mopo = new Mopo(viewerPage);

        try {
            // Open the application
            viewerPage.navigate(BASE_URL);
            viewerPage.waitForLoadState();
            System.out.println("opened browser " + viewerId);

            viewerPage.waitForTimeout(3000);

            mopo.waitForConnectionToSettle();

            viewerPage.screenshot(new Page.ScreenshotOptions()
                    .setPath(Paths.get("./screenshot" + viewerId + ".png")));

            assertThat(viewerPage.getByText("Voting")).isVisible();

            // Should be directed to voting view
            // Find all thumbs-up buttons
            int buttonCount = Item.values().length;

            if (buttonCount == 0) {
                System.out.println("Viewer " + viewerId + ": No voting buttons found");
                return;
            }

            // Each user can cast 10 votes
            for (int vote = 0; vote < 10 && vote < buttonCount; vote++) {
                System.out.println("Voting " + vote + " from viewer " + viewerId);
                // Random short timeout before each vote
                viewerPage.waitForTimeout(random.nextInt(300) + 100);

                // Click a random thumbs-up button
                int buttonIndex = random.nextInt(buttonCount);
                try {
                    //GridPw gridPw = new GridPw(viewerPage.locator("vaadin-grid"));
                    //gridPw.scrollToIndex(buttonIndex);
                    Locator locator = viewerPage.locator("vaadin-button");
                    int count = locator.count();
                    int idx = random.nextInt(count);
                    var btn = locator.nth(idx);
                    mopo.click(btn);

                    System.out.println("Viewer " + viewerId + ": Cast vote " + (vote + 1) + "/10");
                } catch (Exception e) {
                    System.out.println("Viewer " + viewerId + ": Error casting vote - " + e.getMessage());
                }
            }

            Mopo.waitForConnectionToSettle(viewerPage);
            viewerPage.screenshot(new Page.ScreenshotOptions()
                    .setPath(Paths.get("./screenshot" + viewerId + "-end.png")));

            System.out.println("Viewer " + viewerId + ": Completed all votes");

        } catch (Exception e) {
            System.err.println("Viewer " + viewerId + ": Error during voting - " + e.getMessage());
            e.printStackTrace();
        } finally {
            viewerContext.close();
        }
    }
}
