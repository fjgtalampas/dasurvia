/** Appointments and the rules that keep anyone from being booked twice. */
@ApplicationModule(allowedDependencies = {"clinic", "clients", "audit", "database"})
package io.github.fjgtalampas.dasurvia.scheduling;

import org.springframework.modulith.ApplicationModule;
