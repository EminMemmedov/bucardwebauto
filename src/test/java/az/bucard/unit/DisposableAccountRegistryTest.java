package az.bucard.unit;

import az.bucard.auth.DisposableAccountRegistry;
import az.bucard.config.Config;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

public class DisposableAccountRegistryTest {

    @AfterMethod(alwaysRun = true)
    public void resetRegistry() {
        DisposableAccountRegistry.resetForUnitTest();
    }

    @Test(description = "Müvəqqəti e-poçt domenləri avtomatik silinməyə icazəli olmalıdır", groups = {"unit"})
    public void allowsKnownDisposableDomains() {
        Assert.assertTrue(DisposableAccountRegistry.isSafeDisposableEmail("qa_user1@guerrillamailblock.com"));
        Assert.assertTrue(DisposableAccountRegistry.isSafeDisposableEmail("qa_user2@sharklasers.com"));
        Assert.assertTrue(DisposableAccountRegistry.isSafeDisposableEmail("qa_user3@grr.la"));
        Assert.assertTrue(DisposableAccountRegistry.isSafeDisposableEmail("qa_user4@mail.tm"));
        Assert.assertTrue(DisposableAccountRegistry.isSafeDisposableEmail("QA_UPPER@GuerrillaMail.org"));
    }

    @Test(description = "Paylaşılan Pro/Free/real e-poçt ünvanları heç vaxt silinməyə buraxılmamalıdır", groups = {"unit"})
    public void blocksSharedAndPersonalDomains() {
        Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail("akberovramin.azmiu@gmail.com"));
        Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail("noreply@bucard.az"));
        Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail("admin@bucard.az"));
        Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail("someone@gmail.com"));
        Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail("user@outlook.com"));
        Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail("user@mail.ru"));
        Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail("invalid-email"));
        Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail(""));
        Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail(null));

        if (Config.isProLoginAvailable()) {
            Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail(Config.proUser()));
        }
        if (Config.isFreeLoginAvailable()) {
            Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail(Config.freeUser()));
        }
        if (Config.isAuthAvailable()) {
            Assert.assertFalse(DisposableAccountRegistry.isSafeDisposableEmail(Config.testUser()));
        }
    }
}
