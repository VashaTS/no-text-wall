package net.vsh33.notextwall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class LangKeysTest {
	private static final Path LANG_DIR = Path.of("src/main/resources/assets/notextwall/lang");
	private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?s");

	@Test
	void translationsHaveTheSameKeysAsEnUs() throws IOException {
		Map<String, String> en = load("en_us.json");
		assertFalse(en.isEmpty(), "en_us.json should not be empty");
		for (String locale : new String[] {"zh_cn.json", "de_de.json", "fr_fr.json"}) {
			Map<String, String> lang = load(locale);
			assertEquals(en.keySet(), lang.keySet(), locale + " and en_us.json must contain the same keys");
		}
	}

	@Test
	void translationsKeepPlaceholdersAndAreNonBlank() throws IOException {
		Map<String, String> en = load("en_us.json");
		for (String locale : new String[] {"en_us.json", "pl_pl.json", "zh_cn.json", "de_de.json", "fr_fr.json"}) {
			Map<String, String> lang = load(locale);
			assertEquals(en.keySet(), lang.keySet(), locale + " must contain the same keys as en_us.json");
			for (Map.Entry<String, String> entry : lang.entrySet()) {
				assertFalse(entry.getValue().isBlank(), locale + " has a blank value for " + entry.getKey());
				assertEquals(placeholders(en.get(entry.getKey())), placeholders(entry.getValue()),
						locale + " placeholders differ for " + entry.getKey());
			}
		}
	}

	private static Map<String, String> load(String fileName) throws IOException {
		Path path = LANG_DIR.resolve(fileName);
		assertTrue(Files.isRegularFile(path), "missing " + path.toAbsolutePath());
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			return parseLang(reader);
		}
	}

	private static Set<String> placeholders(String value) {
		Set<String> found = new TreeSet<>();
		Matcher matcher = PLACEHOLDER.matcher(value);
		while (matcher.find()) {
			found.add(matcher.group());
		}
		return found;
	}

	/** Minimal JSON object parser for Minecraft lang files: string keys and string values only. */
	private static Map<String, String> parseLang(Reader reader) throws IOException {
		String json = readerToString(reader);
		Map<String, String> values = new LinkedHashMap<>();
		int i = skipWs(json, 0);
		if (i >= json.length() || json.charAt(i) != '{') {
			throw new IOException("lang file must be a JSON object");
		}
		i++;
		while (true) {
			i = skipWs(json, i);
			if (i < json.length() && json.charAt(i) == '}') {
				return values;
			}
			ParseResult key = parseString(json, i);
			i = skipWs(json, key.next);
			if (i >= json.length() || json.charAt(i) != ':') {
				throw new IOException("expected ':' after key " + key.value);
			}
			i = skipWs(json, i + 1);
			ParseResult value = parseString(json, i);
			values.put(key.value, value.value);
			i = skipWs(json, value.next);
			if (i < json.length() && json.charAt(i) == ',') {
				i++;
				continue;
			}
			if (i < json.length() && json.charAt(i) == '}') {
				return values;
			}
			throw new IOException("expected ',' or '}' after value for " + key.value);
		}
	}

	private static ParseResult parseString(String json, int start) throws IOException {
		if (start >= json.length() || json.charAt(start) != '"') {
			throw new IOException("expected string at index " + start);
		}
		StringBuilder out = new StringBuilder();
		for (int i = start + 1; i < json.length(); i++) {
			char c = json.charAt(i);
			if (c == '"') {
				return new ParseResult(out.toString(), i + 1);
			}
			if (c == '\\') {
				if (i + 1 >= json.length()) {
					throw new IOException("unterminated escape");
				}
				char esc = json.charAt(++i);
				out.append(switch (esc) {
					case '"', '\\', '/' -> esc;
					case 'b' -> '\b';
					case 'f' -> '\f';
					case 'n' -> '\n';
					case 'r' -> '\r';
					case 't' -> '\t';
					case 'u' -> {
						if (i + 4 >= json.length()) {
							throw new IOException("unterminated unicode escape");
						}
						int code = Integer.parseInt(json.substring(i + 1, i + 5), 16);
						i += 4;
						yield (char) code;
					}
					default -> throw new IOException("invalid escape \\" + esc);
				});
				continue;
			}
			out.append(c);
		}
		throw new IOException("unterminated string");
	}

	private static int skipWs(String json, int i) {
		while (i < json.length() && Character.isWhitespace(json.charAt(i))) {
			i++;
		}
		return i;
	}

	private static String readerToString(Reader reader) throws IOException {
		StringBuilder out = new StringBuilder();
		char[] buf = new char[4096];
		int n;
		while ((n = reader.read(buf)) >= 0) {
			out.append(buf, 0, n);
		}
		return out.toString();
	}

	private record ParseResult(String value, int next) {
	}
}
