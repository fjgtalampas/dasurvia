package io.github.fjgtalampas.dasurvia;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** TC-08: modules respect their boundaries. */
class ModuleBoundariesTest {

    private final ApplicationModules modules = ApplicationModules.of(DasurviaApplication.class);

    @Test
    void theAppHasTheModulesFromThePlan() {
        assertThat(modules.stream().map(ApplicationModule::getIdentifier).map(Object::toString))
                .containsExactlyInAnyOrder("identity", "clinic", "clients", "scheduling", "audit");
    }

    @Test
    void modulesUseOnlyWhatTheyAreAllowedTo() {
        modules.verify();
    }
}
