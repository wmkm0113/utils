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

package org.nervousync.archive.tar;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.ArchiveDescriptor;
import org.nervousync.archive.CompressionDescriptor;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.ContainerFormat;

import java.util.Objects;

public final class TarUtils {

	@Nonnull
	public static ArchiveDescriptor descriptor(@Nonnull final CompressionFraming framing) {
		return switch (Objects.requireNonNull(framing, "framing")) {
			case GZIP -> new ArchiveDescriptor(ContainerFormat.TAR, CompressionDescriptor.TAR_GZ);
			case BZIP2_STREAM -> new ArchiveDescriptor(ContainerFormat.TAR, CompressionDescriptor.TAR_BZ2);
			case XZ -> new ArchiveDescriptor(ContainerFormat.TAR, CompressionDescriptor.TAR_XZ);
			case RAW -> new ArchiveDescriptor(ContainerFormat.TAR, CompressionDescriptor.TAR);
			default -> throw new IllegalArgumentException("Unknown framing: " + framing);
		};
	}

	private TarUtils() {
	}
}
