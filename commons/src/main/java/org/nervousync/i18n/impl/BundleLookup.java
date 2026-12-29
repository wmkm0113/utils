/*
 * Licensed to the Nervousync Studio (NSYC) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.nervousync.i18n.impl;

import java.util.Collection;
import java.util.function.Predicate;

/** Shared lookup rules for the XML and JSON providers. */
final class BundleLookup {
	static final String COMMONS = "org.nervousync:utils-commons";
	private static final String PREFIX = "org.nervousync:utils-";

	private BundleLookup() {
	}

	static boolean usesCommons(final String bundle, final Collection<String> registered) {
		return bundle.startsWith(PREFIX) && !COMMONS.equals(bundle) && registered.contains(bundle);
	}

	// An exception may live in commons and carry a module's code, or vice versa.
	// Never resolve an ambiguous code by JAR enumeration order.
	static String errorOwner(final String bundle, final Collection<String> registered,
	                         final Predicate<String> definesCode) {
		if (!bundle.startsWith(PREFIX) || definesCode.test(bundle) || !registered.contains(bundle)) {
			return bundle;
		}
		String owner = null;
		for (String candidate : registered) {
			if (candidate.startsWith(PREFIX) && definesCode.test(candidate)) {
				if (owner != null && !owner.equals(candidate)) {
					return bundle;
				}
				owner = candidate;
			}
		}
		return owner == null ? bundle : owner;
	}
}
