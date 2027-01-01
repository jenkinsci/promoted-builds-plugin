package hudson.plugins.promoted_builds;

import org.htmlunit.html.HtmlImage;
import org.htmlunit.html.HtmlPage;
import hudson.model.Cause.UserCause;
import hudson.model.Cause.UserIdCause;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.Issue;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Kohsuke Kawaguchi
 */
@WithJenkins
class PromotedBuildActionTest {

    @Test
    @Issue("JENKINS-47802")
    void promotionHistoryUsesDisplayName(JenkinsRule j) throws Exception {
        FreeStyleProject project = j.createFreeStyleProject("release");
        JobPropertyImpl property = new JobPropertyImpl(project);
        project.addProperty(property);
        PromotionProcess process = property.addProcess("Staging");
        FreeStyleBuild build = j.buildAndAssertSuccess(project);
        Promotion attempt = process.promote2(build, new UserIdCause(), process.isMet(build)).get();

        JenkinsRule.WebClient client = j.createWebClient();
        String href = "../1/promotion/Staging/promotionBuild/1/";
        HtmlPage page = client.getPage(project, "promotion/");
        assertEquals("Staging #1", page.getAnchorByHref(href).asNormalizedText());

        attempt.setDisplayName("Tag v2.4 - #1");
        page = client.getPage(project, "promotion/");
        assertEquals("Staging Tag v2.4 - #1", page.getAnchorByHref(href).asNormalizedText());
    }

    @Test
    void testDeletedPromotionProcess(JenkinsRule j) throws Exception {
        FreeStyleProject p = j.createFreeStyleProject();
        JobPropertyImpl base = new JobPropertyImpl(p);
        p.addProperty(base);
        PromotionProcess foo = base.addProcess("foo");

        // promote a build
        FreeStyleBuild b1 = j.assertBuildStatusSuccess(p.scheduleBuild2(0));
        foo.promote(b1,new UserCause(),new ManualPromotionBadge());

        // now delete the promotion process
        p.removeProperty(base);
        p.addProperty(base=new JobPropertyImpl(p));
        assertTrue(base.getActiveItems().isEmpty());

        // make sure that the page renders OK without any error
        HtmlPage page = j.createWebClient().getPage(p);
        List<?> candidates = page.getByXPath("//IMG");
        for (Object candidate : candidates) {
            if (!(candidate instanceof HtmlImage img)) {
                continue;
            }
	        try {
                assertEquals(200,
                        img.getWebResponse(true).getStatusCode(),
                        "Failed to load " + img.getSrcAttribute());
            } catch (IOException e) {
                throw new AssertionError("Failed to load " + img.getSrcAttribute());
            }
        }
    }
}
