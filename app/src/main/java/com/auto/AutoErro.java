package com.auto;

public class AutoErro extends RuntimeException {
	// erro sem linha conhecida
	public AutoErro(String msg) {
		super(msg);
	}

	public AutoErro(String msg, int linha) {
		super(msg + " (linha " + linha + ")");
	}
}
