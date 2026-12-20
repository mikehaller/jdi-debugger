package com.smartwerkz.debugger;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;

import com.smartwerkz.debugger.model.DRun;
import com.smartwerkz.debugger.model.DRunArgument;
import com.sun.jdi.connect.Connector.Argument;

public class ConverterUtils {
	public static Map<String, String> convertToStrings(
			final Map<String, Argument> arguments) {
		if (arguments == null) {
			return null;
		}
		final Map<String, String> map = new LinkedHashMap<String, String>();
		for (final Entry<String, Argument> entry : arguments.entrySet()) {
			map.put(entry.getKey(), entry.getValue().value());
		}
		return Collections.unmodifiableMap(map);
	}

	public static Collection<DRunArgument> convertToArguments(final DRun run,
			final Map<String, Argument> arguments) {
		final Set<DRunArgument> dRunArguments = new LinkedHashSet<DRunArgument>();
		if (arguments != null) {
			for (final Entry<String, Argument> entry : arguments.entrySet()) {
				final DRunArgument arg = new DRunArgument();
				arg.setDRun(run);
				arg.setKey(entry.getKey());
				arg.setValue(truncate(entry.getValue().value(), 4000));
				dRunArguments.add(arg);
			}
		}
		return Collections.unmodifiableSet(dRunArguments);
	}

	/** Defensive truncation so oversized values can't break persistence. */
	private static String truncate(String value, int maxLength) {
		if (value == null || value.length() <= maxLength) {
			return value;
		}
		return value.substring(0, maxLength);
	}
}
