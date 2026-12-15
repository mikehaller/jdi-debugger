package com.smartwerkz.debugger;

import java.util.List;

import com.smartwerkz.debugger.model.DStep;

public class PrintUtils {

	public static String printSteps(final List<DStep> steps) {
		final StringBuffer sb = new StringBuffer();
		DStep previous = null;
		for (DStep step : steps) {
			/*
			 * Hide duplicate lines due to multiple statements on same line
			 */
			if (previous != null) {
				if (previous.getDeclaringType().equals(step.getDeclaringType())
						&& previous.getMethodName()
								.equals(step.getMethodName())
						&& previous.getLineNumber()
								.equals(step.getLineNumber())) {
					continue;
				}
			}
			for (int i = 1; i < step.getStackFrameDepth(); i++) {
				sb.append(" ");
			}
			sb.append(step.getDeclaringType());
			sb.append(".");
			sb.append(step.getMethodName());
			sb.append(":");
			sb.append(step.getLineNumber());
			sb.append("\n");
			previous = step;
		}
		return sb.toString();
	}

}
