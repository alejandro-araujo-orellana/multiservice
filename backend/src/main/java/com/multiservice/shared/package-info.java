/**
 * Shared kernel: value objects (Money, GeoPoint), ids and base exceptions used by every module.
 * Declared OPEN so other modules may use its types directly.
 */
@ApplicationModule(type = ApplicationModule.Type.OPEN)
package com.multiservice.shared;

import org.springframework.modulith.ApplicationModule;
