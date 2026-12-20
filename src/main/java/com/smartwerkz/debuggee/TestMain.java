package com.smartwerkz.debuggee;

import java.math.BigDecimal;

public class TestMain {

	/**
	 * @param args command line arguments (unused)
	 */
	public static void main(String[] args) {
		System.out.println("From Debuggee: Hello World!");
		doSomething();
		String foo = "bar";
		System.out.println("Foo = "+foo);
		BigDecimal bigDecimal = new BigDecimal("123.456");
		String value = bigDecimal.toEngineeringString();
		System.out.println("Value = "+value);
	}

	private static void doSomething() {
		System.out.println("doSomething()");
		for (int x = 0; x < 3; x++) {
			doAnotherThing(x);
		}
	}

	private static void doAnotherThing(int i) {
		System.out.println("doAnotherThing(" + i + ")");
	}

}
