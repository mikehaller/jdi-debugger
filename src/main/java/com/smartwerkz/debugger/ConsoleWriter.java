package com.smartwerkz.debugger;

import java.io.IOException;
import java.io.InputStream;

public class ConsoleWriter {

	public ConsoleWriter(final InputStream inputStream) {
		Runnable runnable = new Runnable() {

			@Override
			public void run() {
				byte[] buf = new byte[1024];
				while (true) {
					try {
						int read = inputStream.read(buf);
						if (read > 0) {
							System.out.println("<<<:"
									+ new String(buf, 0, read));
						}
						if (read == -1) {
							return;
						}
					} catch (IOException e) {
						e.printStackTrace();
					}
				}
			}
		};
		Thread thread = new Thread(runnable);
		thread.start();
	}

}
