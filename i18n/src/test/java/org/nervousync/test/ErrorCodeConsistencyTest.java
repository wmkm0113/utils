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

package org.nervousync.test;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.CatchTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;
import jakarta.annotation.Nonnull;
import org.junit.jupiter.api.Test;
import org.nervousync.beans.i18n.BundleMessage;
import org.nervousync.beans.i18n.BundleResource;
import org.nervousync.commons.i18n.InternationalizationGlobals;
import org.nervousync.exceptions.network.NetworkInfoException;
import org.nervousync.i18n.MessageAgent;
import org.nervousync.utils.i18n.LocaleUtils;
import org.nervousync.utils.i18n.MultilingualUtils;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ErrorCodeConsistencyTest {

	private final Map<Long, String> keys = new HashMap<>();
	private final Map<Long, Integer> arity = new HashMap<>();
	private final Map<String, String> owners = new HashMap<>();
	private final Set<String> unused = new TreeSet<>();
	private final Set<Long> usedCodes = new HashSet<>();
	private final Map<String, Integer> arguments = new HashMap<>();

	@Test
	void defaultLanguageAndFallbackWorkDuringExceptionConstruction() {
		Locale previous = Locale.forLanguageTag(LocaleUtils.defaultLanguage());
		try {
			LocaleUtils.defaultLocale(Locale.CHINA);
			assertEquals("网络接口实例对象为空", new NetworkInfoException(0x0000001A0001L).getMessage());
			MessageAgent agent = MultilingualUtils.newAgent(NetworkInfoException.class);
			assertEquals("网络接口实例对象为空", agent.errorMessage(0x0000001A0001L, "fr-FR"));
			assertEquals("网络接口实例对象为空", agent.errorMessage(0x0000001A0001L, "zh"));
			LocaleUtils.defaultLocale(Locale.US);
			assertEquals("The network interface instance object is null",
					new NetworkInfoException(0x0000001A0001L).getMessage());
			LocaleUtils.defaultLocale(Locale.FRANCE);
			assertEquals("The network interface instance object is null",
					new NetworkInfoException(0x0000001A0001L).getMessage());
			Throwable cause = new IllegalArgumentException();
			NetworkInfoException unknown = new NetworkInfoException(0x0000ABCDEF01L, cause);
			assertSame(cause, unknown.getCause());
			assertTrue(unknown.getMessage().contains("0x0000ABCDEF01"));
		} finally {
			LocaleUtils.defaultLocale(previous);
		}
	}

	private static Path projectRoot() {
		Path cwd = Path.of("").toAbsolutePath();
		return Files.isDirectory(cwd.resolve("commons")) ? cwd : cwd.getParent();
	}

	@Test
	void catalogMatchesAllExceptionCalls() throws IOException {
		Path root = projectRoot();
		List<Path> sources = new ArrayList<>();
		try (Stream<Path> modules = Files.list(root)) {
			for (Path module : (Iterable<Path>) modules::iterator) {
				if (!Files.isRegularFile(module.resolve("pom.xml"))) {
					continue;
				}
				for (String scope : List.of("main", "test")) {
					Path src = module.resolve("src").resolve(scope);
					Path directory = src.resolve("resources/META-INF");
					if (Files.isDirectory(directory)) {
						checkBundle(directory, module.getFileName().toString(), scope.equals("test"));
					}
					if (Files.isDirectory(src.resolve("java"))) {
						try (Stream<Path> files = Files.walk(src.resolve("java"))) {
							files.filter(path -> path.toString().endsWith(".java")).forEach(sources::add);
						}
					}
				}
			}
		}
		assertEquals("Null_Network_Interface_Error", keys.get(0x0000001A0001L));
		assertEquals("Entry_Path_Is_Empty", keys.get(0x0000001A0101L));
		checkSources(sources);
		unused.removeAll(keys.values());
		assertTrue(unused.isEmpty(), () -> "Unreferenced message keys: " + unused);

		// Only explicitly retained codes may be unused. Lock both their values and their meanings.
		Properties retained = new Properties();
		try (InputStream input = Files.newInputStream(root.resolve("i18n/src/test/resources/compatibility-codes.properties"))) {
			retained.load(input);
		}
		Map<String, String> inactive = new TreeMap<>();
		keys.forEach((code, key) -> {
			if (!usedCodes.contains(code)) {
				inactive.put(String.format(Locale.ROOT, "0x%012X", code), key);
			}
		});
		assertEquals(retained, inactive, "Review changes to unused and compatibility error codes");
	}

	private void checkBundle(Path directory, String module, boolean test) throws IOException {
		Path json = directory.resolve("i18n/Resources.json");
		Path codesFile = directory.resolve("ErrorCode.xml");
		Path base = directory.resolve("Resources.xml");
		try (Stream<Path> files = Files.list(directory)) {
			if (!Files.exists(json) && !Files.exists(codesFile) && files.noneMatch(file ->
					file.getFileName().toString().matches("i18n\\.xml|Resources.*\\.xml"))) {
				return;
			}
		}
		Properties english = load(base);
		Properties codes = Files.exists(codesFile) ? load(codesFile) : new Properties();
		String label = directory.toString();
		Set<String> locales = Set.of("en-US", "zh-CN");
		// Later reactor modules may still be waiting for generate-resources. The all module
		// requires both generated files and checks the runtime catalog after all modules build.
		Path config = directory.resolve("i18n.xml");
		if (test || Files.exists(config)) {
			Properties metadata = load(config);
			assertEquals("org.nervousync", metadata.getProperty("groupId"), label);
			assertEquals("utils-" + module, metadata.getProperty("bundle"), label);
			assertEquals(locales, Set.of(metadata.getProperty("languages").split(",")), label);
		}
		BundleResource bundle = null;
		if (test || Files.exists(json)) {
			try (InputStream input = Files.newInputStream(json)) {
				bundle = InternationalizationGlobals.readResource(input);
			}
			assertEquals("org.nervousync", bundle.getGroupId(), label);
			assertEquals("utils-" + module, bundle.getBundle(), label);
			assertEquals(locales, bundle.getBundleMessages().keySet(), label);
			assertEquals(Map.of("en", "en-US", "zh", "zh-CN"), bundle.getAliasLocale(), label);
			assertEquals(codes, bundle.getErrorCodes() == null ? Map.of() : bundle.getErrorCodes(), label);
		}
		for (String key : english.stringPropertyNames()) {
			String id = test ? module + "/test/" + key : key;
			assertFalse(key.isBlank(), label);
			assertNull(owners.put(id, module), "Duplicate key " + id + " in " + label);
			unused.add(id);
			String pattern = english.getProperty(key);
			int count = new MessageFormat(pattern.replace("'", "''"), Locale.US).getFormatsByArgumentIndex().length;
			arguments.put(id, count);
		}
		for (String locale : locales) {
			Properties localized = load(directory.resolve("Resources-" + locale + ".xml"));
			Map<String, BundleMessage> messages = bundle == null ? null : bundle.getBundleMessages().get(locale);
			assertEquals(english.keySet(), localized.keySet(), label + " " + locale);
			if (messages != null) {
				assertEquals(english.keySet(), messages.keySet(), json + " " + locale);
			}
			if ("en-US".equals(locale)) {
				assertEquals(english, localized, label);
			}
			for (String key : english.stringPropertyNames()) {
				String pattern = localized.getProperty(key);
				String context = label + " " + locale + " " + key;
				assertFalse(pattern.isBlank(), context);
				if (messages != null) {
					assertEquals(pattern, messages.get(key).getPattern(), context);
				}
				Locale language = Locale.forLanguageTag(locale);
				new MessageFormat(pattern.replace("'", "''"), language);
				com.ibm.icu.text.MessageFormat formatter = new com.ibm.icu.text.MessageFormat(pattern, language);
				Set<String> expected = new HashSet<>();
				int count = arguments.get(test ? module + "/test/" + key : key);
				for (int index = 0; index < count; index++) {
					expected.add(Integer.toString(index));
				}
				assertEquals(expected, formatter.getArgumentNames(), context);
			}
		}
		for (String code : codes.stringPropertyNames()) {
			String key = codes.getProperty(code);
			assertFalse(test, label);
			assertTrue(code.matches("0x[0-9A-F]{12}"), label + " " + code);
			assertTrue(english.containsKey(key), label + " " + code + " -> " + key);
			assertNull(keys.put(Long.decode(code), key), "Duplicate code " + code + " in " + label);
			arity.put(Long.decode(code), arguments.get(key));
		}
	}

	@Nonnull
	private static Properties load(Path file) throws IOException {
		Properties result = new Properties() {
			private static final long serialVersionUID = 7327928101459976552L;

			@Override
			public synchronized Object put(Object key, Object value) {
				assertFalse(containsKey(key), "Duplicate key " + key + " in " + file);
				return super.put(key, value);
			}
		};
		try (InputStream input = Files.newInputStream(file)) {
			result.loadFromXML(input);
		}
		return result;
	}

	private void checkSources(List<Path> sources) throws IOException {
		JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		assertNotNull(compiler, "Run these tests with a JDK");
		try (StandardJavaFileManager files = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
			JavacTask task = (JavacTask) compiler.getTask(null, files, null, List.of("-proc:none"), null,
					files.getJavaFileObjectsFromPaths(sources));
			List<CompilationUnitTree> units = new ArrayList<>();
			Set<String> types = new HashSet<>();
			for (CompilationUnitTree unit : task.parse()) {
				units.add(unit);
				unit.getTypeDecls().forEach(tree -> {
					if (tree instanceof ClassTree && "AbstractException".equals(
							String.valueOf(((ClassTree) tree).getExtendsClause()))) {
						types.add(((ClassTree) tree).getSimpleName().toString());
					}
				});
			}
			assertTrue(types.contains("CryptoException"));
			types.add("ArchiveException");
			CallScanner scanner = new CallScanner(types);
			units.forEach(unit -> scanner.scan(unit, null));
			assertEquals(types, scanner.checked);
		}
	}

	private final class CallScanner extends TreeScanner<Void, String> {
		private final Set<String> types;
		private final Set<String> checked = new HashSet<>();
		private String source;
		private String module;
		private boolean test;
		private boolean slf4j;
		private boolean jdkZip;

		CallScanner(Set<String> types) {
			this.types = types;
		}

		@Override
		public Void visitCompilationUnit(CompilationUnitTree unit, String cause) {
			Path path = Path.of(unit.getSourceFile().toUri());
			source = path.toString();
			Path src = path;
			while (!src.endsWith("src")) {
				src = src.getParent();
			}
			module = src.getParent().getFileName().toString();
			test = path.startsWith(src.resolve("test"));
			slf4j = unit.getImports().stream().anyMatch(i -> i.getQualifiedIdentifier().toString().equals("org.slf4j.LoggerFactory"));
			jdkZip = unit.getImports().stream().anyMatch(i -> i.getQualifiedIdentifier().toString().equals("java.util.zip.ZipException"));
			return super.visitCompilationUnit(unit, cause);
		}

		@Override
		public Void visitCatch(CatchTree tree, String cause) {
			return super.visitCatch(tree, tree.getParameter().getName().toString());
		}

		private boolean canAccess(String owner) {
			// utils-all integration tests exercise the complete catalog through its module dependencies.
			return owner != null && (module.equals(owner) || "commons".equals(owner) || (test && "all".equals(module)));
		}

		private void checkKey(ExpressionTree expr, int supplied) {
			if (expr instanceof ConditionalExpressionTree) {
				ConditionalExpressionTree choice = (ConditionalExpressionTree) expr;
				checkKey(choice.getTrueExpression(), supplied);
				checkKey(choice.getFalseExpression(), supplied);
			} else if (expr instanceof LiteralTree) {
				String key = String.valueOf(((LiteralTree) expr).getValue());
				String local = module + "/test/" + key;
				String id = test && owners.containsKey(local) ? local : key;
				assertTrue(canAccess(owners.get(id)),
						source + " cannot resolve " + key + " from " + owners.get(id));
				// Test lookups cannot keep a production-only entry alive.
				if (!test || id.equals(local)) {
					unused.remove(id);
				}
				assertTrue(supplied >= arguments.get(id), source + " missing arguments for " + key);
			}
		}

		@Override
		public Void visitAnnotation(AnnotationTree annotation, String cause) {
			for (ExpressionTree item : annotation.getArguments()) {
				if (item instanceof AssignmentTree) {
					AssignmentTree assignment = (AssignmentTree) item;
					if (assignment.getVariable().toString().matches("titleKey|descriptionKey")) {
						checkKey(assignment.getExpression(), 0);
					}
				}
			}
			return super.visitAnnotation(annotation, cause);
		}

		@Override
		public Void visitMethodInvocation(MethodInvocationTree call, String cause) {
			String method = call.getMethodSelect().toString().replaceFirst("^.*\\.", "");
			List<? extends ExpressionTree> args = call.getArguments();
			if (!args.isEmpty()) {
				if (call.getMethodSelect().toString().matches("ArchiveException\\.(wrap|propagate)")) {
					checkCode(args.get(0), 0, true, call.toString());
				} else if ("findMessage".equals(method) || (!slf4j && method.matches("error|warn|info|trace|debug"))) {
					boolean hasCause = args.size() > 1 && args.get(1).toString().equals(cause);
					checkKey(args.get(0), args.size() - (hasCause ? 2 : 1));
				} else if ("skipUnsafeEntry".equals(method) && args.get(1) instanceof LiteralTree) {
					checkCode(args.get(1), args.size() - 2, true, call.toString());
				} else if ("errorMessage".equals(method) && args.get(0) instanceof LiteralTree) {
					checkCode(args.get(0), -1, false, call.toString());
				}
			}
			return super.visitMethodInvocation(call, cause);
		}

		private void checkCode(ExpressionTree expr, int count, boolean archive, String call) {
			String label = source + " " + call;
			assertInstanceOf(LiteralTree.class, expr, label);
			long code = ((Number) ((LiteralTree) expr).getValue()).longValue();
			if (test && code == 0x0000ABCDEF01L) {
				return;
			}
			assertTrue(keys.containsKey(code), label);
			String owner = owners.get(keys.get(code));
			assertTrue(canAccess(owner), label + " requires " + owner);
			if (!test) {
				usedCodes.add(code);
				// Archive exceptions may carry diagnostic context (e.g. an entry path) absent from the public text.
				if (count >= 0 && !(archive && arity.get(code) == 0)) {
					assertEquals(arity.get(code).intValue(), count, label);
				}
			}
		}

		@Override
		public Void visitNewClass(NewClassTree tree, String cause) {
			String type = tree.getIdentifier().toString().replaceFirst("^org\\.nervousync\\..*\\.", "");
			if (!test && "archive".equals(module)) {
				assertFalse(type.equals("IOException") || type.equals("java.io.IOException"), source + " " + tree);
				// The factory receives the code from a checked wrap/propagate call site.
				if (source.endsWith("ArchiveException.java") && "ArchiveException".equals(type)
						&& "errorCode".equals(tree.getArguments().get(0).toString())) {
					return super.visitNewClass(tree, cause);
				}
			}
			if (types.contains(type) && !(jdkZip && "ZipException".equals(type))) {
				List<? extends ExpressionTree> args = tree.getArguments();
				if (!test) {
					checked.add(type);
				}
				if (!test || args.get(0) instanceof LiteralTree) {
					// A caught throwable binds to the cause overload and consumes no placeholder.
					boolean hasCause = args.size() > 1 && args.get(1).toString().equals(cause);
					checkCode(args.get(0), args.size() - (hasCause ? 2 : 1), "ArchiveException".equals(type), tree.toString());
				}
			}
			return super.visitNewClass(tree, cause);
		}
	}
}
