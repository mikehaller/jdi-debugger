package com.smartwerkz.debuggee;

/**
 * Debuggee for exercising the debugger's advanced features:
 * <ul>
 * <li>throws and catches an exception</li>
 * <li>writes a field that the debugger watches (watchpoint)</li>
 * <li>calls a method that the debugger sets a breakpoint on</li>
 * <li>produces monitor contention with two threads</li>
 * </ul>
 * Runs fully headless: no stdin, deterministic-ish timing, exits on its own
 * so the recording session terminates.
 */
public class AdvancedTestMain {

	/** Written once below; the debugger arms a watchpoint on it. */
	public static volatile int watchedField;

	private static final Object LOCK = new Object();

	public static void main(String[] args) throws Exception {
		// 1. Exception scenario: thrown and caught internally so the run
		//    continues and terminates.
		try {
			throw new IllegalStateException("boom");
		} catch (IllegalStateException e) {
			System.out.println("caught: " + e.getMessage());
		}

		// 2. Watchpoint scenario: a single write to the watched field.
		watchedField = 42;

		// 3. Breakpoint scenario: the debugger breakpoints this method.
		breakpointTarget();

		// 4. Monitor contention: t1 holds LOCK while sleeping, t2 tries to
		//    enter and gets a MonitorContendedEnterEvent.
		final Thread t1 = new Thread(new Runnable() {
			@Override
			public void run() {
				synchronized (LOCK) {
					try {
						Thread.sleep(200);
					} catch (InterruptedException e) {
						// not expected
					}
				}
			}
		}, "contender-1");
		final Thread t2 = new Thread(new Runnable() {
			@Override
			public void run() {
				synchronized (LOCK) {
					System.out.println("t2 acquired the lock");
				}
			}
		}, "contender-2");
		t1.start();
		// Give t1 time to acquire the lock so t2 really contends.
		Thread.sleep(50);
		t2.start();
		t1.join();
		t2.join();

		System.out.println("AdvancedTestMain done");
	}

	public static void breakpointTarget() {
		System.out.println("breakpoint target reached");
	}

}