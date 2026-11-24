package az.bucard.reporting;

import org.testng.IAnnotationTransformer;
import org.testng.IRetryAnalyzer;
import org.testng.annotations.ITestAnnotation;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Attaches {@link TransientFailureRetryAnalyzer} to all TestNG test methods unless overridden.
 */
public final class RetryAnnotationTransformer implements IAnnotationTransformer {
    @Override
    public void transform(ITestAnnotation annotation, Class testClass, Constructor testConstructor, Method testMethod) {
        Class<? extends IRetryAnalyzer> existing = annotation.getRetryAnalyzerClass();
        if (existing == null || existing.getName().endsWith("DisabledRetryAnalyzer")) {
            annotation.setRetryAnalyzer(TransientFailureRetryAnalyzer.class);
        }
    }
}
