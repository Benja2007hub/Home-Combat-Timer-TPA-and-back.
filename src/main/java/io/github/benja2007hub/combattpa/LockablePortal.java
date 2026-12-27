package io.github.benja2007hub.combattpa;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Portals that operators can lock. */
public enum LockablePortal implements StringRepresentable {
	NETHER("nether", "Nether portals"),
	END("end", "End portals");

	static final Codec<LockablePortal> CODEC = StringRepresentable.fromEnum(LockablePortal::values);

	private final String id;
	private final String displayName;

	LockablePortal(String id, String displayName) {
		this.id = id;
		this.displayName = displayName;
	}

	@Override
	public String getSerializedName() {
		return this.id;
	}

	public String displayName() {
		return this.displayName;
	}
}
