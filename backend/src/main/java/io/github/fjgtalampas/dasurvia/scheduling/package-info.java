/** Appointments and the rules that keep anyone from being booked twice. */
@ApplicationModule(allowedDependencies = {"identity", "clinic", "clients", "audit", "database", "web"})
package io.github.fjgtalampas.dasurvia.scheduling;

import org.springframework.modulith.ApplicationModule;
