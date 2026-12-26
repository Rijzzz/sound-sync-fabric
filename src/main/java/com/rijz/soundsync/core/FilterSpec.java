package com.rijz.soundsync.core;

public enum FilterSpec {
	BASSBOOST("bassboost", "bass=g=10"), NIGHTCORE("nightcore",
			"asetrate=48000*1.25,aresample=48000,bass=g=5"), VAPORWAVE("vaporwave",
					"asetrate=48000*0.8,aresample=48000,atempo=1.1"), AUDIO_8D("3d", "apulsator=hz=0.125"), KARAOKE(
							"karaoke", "stereotools=mlev=0.1"), ECHO("echo", "aecho=0.8:0.9:1000:0.3"), SURROUND(
									"surround", "surround"), TREMOLO("tremolo", "tremolo"), FLANGER("flanger",
											"flanger"), GATE("gate", "agate"), HAAS("haas", "haas"), REVERSE("reverse",
													"areverse"), MCOMPAND("mcompand", "mcompand"), PHASER("phaser",
															"aphaser"), EARWAX("earwax", "earwax");

	private final String id;
	private final String ffmpegExpr;

	FilterSpec(String id, String ffmpegExpr) {
		this.id = id;
		this.ffmpegExpr = ffmpegExpr;
	}

	public String id() {
		return id;
	}

	public String ffmpegExpr() {
		return ffmpegExpr;
	}

	public String langKey() {
		return "soundsync.filter." + id;
	}

	public static FilterSpec fromId(String id) {
		if (id == null) {
			return null;
		}
		String norm = id.trim().toLowerCase();
		for (FilterSpec spec : values()) {
			if (spec.id.equals(norm)) {
				return spec;
			}
		}
		return null;
	}
}
