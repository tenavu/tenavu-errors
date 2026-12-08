/*
 * The extension Mule applications declare. Why: it fixes the public names (XML prefix and
 * namespace, the shipped files), which cannot change after the first publication.
 */
package com.tenavu.errors;

import org.mule.runtime.extension.api.annotation.Configurations;
import org.mule.runtime.extension.api.annotation.Export;
import org.mule.runtime.extension.api.annotation.Extension;
import org.mule.runtime.extension.api.annotation.dsl.xml.Xml;
import org.mule.runtime.extension.api.annotation.error.ErrorTypes;
import org.mule.sdk.api.annotation.JavaVersionSupport;
import org.mule.sdk.api.meta.JavaVersion;

/** Error handling following the tenavu contract. */
@Extension(name = "Tenavu Errors", vendor = "Tenavu")
@Xml(prefix = "tenavu-errors", namespace = "http://tenavu.com/schema/mule/tenavu-errors")
@JavaVersionSupport({JavaVersion.JAVA_17})
@Configurations(TenavuErrorsConfig.class)
@ErrorTypes(CompositeErrorType.class)
@Export(resources = {"tenavu/errors.xml", "tenavu/errors-with-logger.xml"})
public class TenavuErrorsExtension {
}
