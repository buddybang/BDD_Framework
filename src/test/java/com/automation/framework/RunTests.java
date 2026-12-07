package com.automation.framework;

import io.cucumber.testng.AbstractTestNGCucumberTests;
import io.cucumber.testng.CucumberOptions;
import org.testng.annotations.DataProvider;

/**
 * Runs the feature files. Normally started with Maven:
 *
 *   mvn clean test                                          all scenarios (except @wip)
 *   mvn clean test -Dcucumber.filter.tags="@smoke"          only scenarios tagged @smoke
 *   mvn clean test -Dthreads=4                              4 scenarios at the same time
 *   mvn clean test -Denvironment=uat -Dbrowser=edge         another environment / browser
 *
 * Failed scenarios are listed in target/failed-scenarios.txt; run only those again with
 *   mvn test -Dcucumber.features=@target/failed-scenarios.txt
 */
@CucumberOptions(
        features = "classpath:features",
        glue = "com.automation.framework.steps",
        monochrome = true,
        plugin = {
                "pretty",
                "io.qameta.allure.cucumber7jvm.AllureCucumber7Jvm",
                "html:target/cucumber-report.html",
                "rerun:target/failed-scenarios.txt"
        })
public class RunTests extends AbstractTestNGCucumberTests {

    /** parallel = true: -Dthreads decides how many scenarios run at once (1 = one after another). */
    @Override
    @DataProvider(parallel = true)
    public Object[][] scenarios() {
        return super.scenarios();
    }
}
