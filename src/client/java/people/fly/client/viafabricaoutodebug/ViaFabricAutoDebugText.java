package people.fly.client.viafabricaoutodebug;

import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import people.fly.client.viafabricaoutodebug.ViaFabricAutoDebug.AutoDecision;
import people.fly.client.viafabricaoutodebug.ViaFabricAutoDebug.RequestedSource;
import people.fly.client.viafabricaoutodebug.ViaFabricAutoDebug.VersionInfo;

import java.net.InetSocketAddress;

/**
 * Builds the human readable ViaFabric auto-mode diagnostics.
 *
 * <p>The localized {@link Text} variants are used for the disconnect screen and the chat message;
 * the plain English variant is written to the log so bug reports remain readable regardless of the
 * client language.</p>
 */
final class ViaFabricAutoDebugText {
	private static final String PREFIX = "debugging-12111.viaFabricAutoDebug.";

	private ViaFabricAutoDebugText() {
	}

	// ------------------------------------------------------------------ localized text

	static MutableText buildScreen(AutoDecision decision) {
		return buildText(decision);
	}

	static MutableText buildChat(AutoDecision decision) {
		return buildText(decision);
	}

	private static MutableText buildText(AutoDecision decision) {
		MutableText out = Text.translatable(PREFIX + "header");
		appendLine(out, Text.translatable(PREFIX + "line.requested", requestedSourceText(decision)));
		String host = hostText(decision);
		appendLine(out, Text.translatable(PREFIX + "line.address", decision.remoteAddress, host));
		appendLine(out, Text.translatable(PREFIX + "line.client", versionText(decision.clientProtocol)));
		appendLine(out, Text.translatable(PREFIX + "line.detect", detectText(decision)));
		appendLine(out, Text.translatable(PREFIX + "line.candidate", candidateText(decision)));
		appendLine(out, Text.translatable(PREFIX + "line.blocked",
				observedYesNo(decision.blockedChecked, decision.blocked)));
		appendLine(out, Text.translatable(PREFIX + "line.supported",
				observedYesNo(decision.supportedChecked, decision.supported)));
		appendLine(out, Text.translatable(PREFIX + "line.fallback", fallbackText(decision)));
		appendLine(out, Text.translatable(PREFIX + "line.final", versionText(decision.finalVersion)));
		appendLine(out, Text.translatable(PREFIX + "line.verdict", verdictText(decision)));
		return out;
	}

	private static void appendLine(MutableText out, Text line) {
		out.append(Text.literal("\n")).append(line);
	}

	private static String hostText(AutoDecision decision) {
		return decision.hostName != null && !decision.hostName.isEmpty() ? decision.hostName : decision.remoteAddress;
	}

	private static Text requestedSourceText(AutoDecision decision) {
		return switch (decision.requestedSource) {
			case ADDRESS -> Text.translatable(PREFIX + "requestedSource.address");
			case CONFIG -> Text.translatable(PREFIX + "requestedSource.config");
		};
	}

	private static MutableText versionText(VersionInfo info) {
		if (info == null) {
			return Text.translatable(PREFIX + "none");
		}
		String protocol = info.protocol() == Integer.MIN_VALUE ? "?" : Integer.toString(info.protocol());
		MutableText text = Text.translatable(PREFIX + "versionFormat", info.name(), protocol);
		if (!info.known()) {
			text.append(Text.translatable(PREFIX + "unknownSuffix"));
		}
		return text;
	}

	private static Text candidateText(AutoDecision decision) {
		return decision.candidateServerVersion != null
				? versionText(decision.candidateServerVersion)
				: Text.translatable(PREFIX + "none");
	}

	private static Text observedYesNo(boolean observed, boolean value) {
		if (!observed) {
			return Text.translatable(PREFIX + "notObserved");
		}
		return Text.translatable(PREFIX + (value ? "yes" : "no"));
	}

	private static Text detectText(AutoDecision decision) {
		if (!(decision.address instanceof InetSocketAddress)) {
			return Text.translatable(PREFIX + "detect.notRun");
		}
		if (!decision.detectCalled && !decision.detectFutureSeen && !decision.getNowCalled && !decision.detectReturnedNull) {
			return Text.translatable(PREFIX + "detect.noFuture");
		}

		MutableText text = Text.empty();
		if (decision.getNowCalled) {
			if (decision.immediateThrowable != null) {
				text.append(Text.translatable(PREFIX + "detect.immediateError",
						ViaFabricAutoDebug.throwableText(decision.immediateThrowable)));
			} else if (decision.immediateResult != null) {
				text.append(Text.translatable(PREFIX + "detect.immediateResult", versionText(decision.immediateResult)));
			} else {
				text.append(Text.translatable(PREFIX + "detect.immediateNull"));
			}
		} else {
			text.append(Text.translatable(PREFIX + "detect.immediateNotCaptured"));
		}
		text.append(Text.literal("; "));

		if (decision.futureCompleted) {
			if (decision.futureFailure != null) {
				text.append(Text.translatable(PREFIX + "detect.finalFailure",
						ViaFabricAutoDebug.throwableText(decision.futureFailure)));
			} else if (decision.futureResult != null) {
				boolean late = decision.immediateResult == null && decision.immediateThrowable == null;
				text.append(Text.translatable(PREFIX + (late ? "detect.finalResultLate" : "detect.finalResult"),
						versionText(decision.futureResult)));
			} else {
				text.append(Text.translatable(PREFIX + "detect.finalNull"));
			}
		} else if (decision.detectFutureSeen) {
			text.append(Text.translatable(PREFIX + "detect.finalPending"));
		} else {
			text.append(Text.translatable(PREFIX + "detect.noFuture"));
		}
		return text;
	}

	private static Text fallbackText(AutoDecision decision) {
		if (!decision.blockedChecked || !decision.supportedChecked) {
			return Text.translatable(PREFIX + "fallback.unknown");
		}
		boolean blocked = decision.blocked;
		boolean unsupported = !decision.supported;
		if (!blocked && !unsupported) {
			return Text.translatable(PREFIX + "fallback.none");
		}
		if (blocked && unsupported) {
			return Text.translatable(PREFIX + "fallback.both");
		}
		return Text.translatable(PREFIX + (blocked ? "fallback.blocked" : "fallback.unsupported"));
	}

	private static Text verdictText(AutoDecision decision) {
		VersionInfo candidate = decision.candidateServerVersion;
		VersionInfo finalVersion = decision.finalVersion;
		if (!decision.blockedChecked || !decision.supportedChecked || finalVersion == null) {
			return Text.translatable(PREFIX + "verdict.incomplete",
					observedYesNo(decision.blockedChecked, decision.blocked),
					observedYesNo(decision.supportedChecked, decision.supported),
					versionText(finalVersion));
		}

		boolean noCandidate = candidate == null || candidate.protocol() == -2;
		boolean fallback = decision.blocked || !decision.supported;
		if (!fallback) {
			return Text.translatable(PREFIX + "verdict.adopted", versionText(candidate), versionText(finalVersion));
		}
		if (decision.blocked) {
			if (noCandidate) {
				return Text.translatable(PREFIX + "verdict.fallbackBlockedNoVersion", versionText(finalVersion));
			}
			return Text.translatable(PREFIX + "verdict.fallbackBlocked", versionText(candidate), versionText(finalVersion));
		}
		if (noCandidate) {
			return Text.translatable(PREFIX + "verdict.fallbackUnknown", versionText(finalVersion));
		}
		if (!candidate.known()) {
			return Text.translatable(PREFIX + "verdict.fallbackUnsupportedUnknown",
					versionText(candidate), versionText(finalVersion));
		}
		return Text.translatable(PREFIX + "verdict.fallbackUnsupported",
				versionText(candidate), versionText(finalVersion));
	}

	// ------------------------------------------------------------------ plain English (log)

	static String buildPlain(AutoDecision decision) {
		StringBuilder out = new StringBuilder();
		out.append("[debugging-12111] ViaFabric auto-mode version mismatch diagnostic:");
		appendLine(out, "- Auto mode requested: -2 (auto); source: "
				+ (decision.requestedSource == RequestedSource.ADDRESS
				? "server address override (AddressParser)"
				: "ViaFabric config client-side-version"));
		appendLine(out, "- Remote address: " + decision.remoteAddress + " (host: " + hostText(decision) + ")");
		appendLine(out, "- Client protocol: " + plainVersion(decision.clientProtocol));
		appendLine(out, "- Auto-detection: " + plainDetect(decision));
		appendLine(out, "- Server version before fallback check: "
				+ (decision.candidateServerVersion != null ? plainVersion(decision.candidateServerVersion) : "(none)"));
		appendLine(out, "- Address in client-side-force-disable: "
				+ plainYesNo(decision.blockedChecked, decision.blocked));
		appendLine(out, "- ViaVersion supports translating candidate to client: "
				+ plainYesNo(decision.supportedChecked, decision.supported));
		appendLine(out, "- Fallback applied: " + plainFallback(decision));
		appendLine(out, "- Final version used for the connection: " + plainVersion(decision.finalVersion));
		appendLine(out, "- Basis: " + plainVerdict(decision));
		return out.toString();
	}

	private static void appendLine(StringBuilder out, String line) {
		out.append('\n').append(line);
	}

	private static String plainVersion(VersionInfo info) {
		return info == null ? "(none)" : ViaFabricAutoDebug.plain(info);
	}

	private static String plainYesNo(boolean observed, boolean value) {
		if (!observed) {
			return "not observed";
		}
		return value ? "yes" : "no";
	}

	private static String plainDetect(AutoDecision decision) {
		if (!(decision.address instanceof InetSocketAddress)) {
			return "not run (remote address is not an InetSocketAddress)";
		}
		if (!decision.detectCalled && !decision.detectFutureSeen && !decision.getNowCalled && !decision.detectReturnedNull) {
			return "detectVersion did not return a future (exception thrown, see ViaFabric log)";
		}

		StringBuilder out = new StringBuilder();
		if (decision.getNowCalled) {
			if (decision.immediateThrowable != null) {
				out.append("getNow threw ").append(ViaFabricAutoDebug.throwableText(decision.immediateThrowable));
			} else if (decision.immediateResult != null) {
				out.append("returned ").append(plainVersion(decision.immediateResult)).append(" at decision time");
			} else {
				out.append("no result at decision time (getNow returned null)");
			}
		} else {
			out.append("decision-time getNow result not captured");
		}
		out.append("; ");

		if (decision.futureCompleted) {
			if (decision.futureFailure != null) {
				out.append("final failure: ").append(ViaFabricAutoDebug.throwableText(decision.futureFailure));
			} else if (decision.futureResult != null) {
				boolean late = decision.immediateResult == null && decision.immediateThrowable == null;
				out.append("final result ").append(plainVersion(decision.futureResult));
				if (late) {
					out.append(" (arrived after the decision was made)");
				}
			} else {
				out.append("final result none (future completed with null; status query failed)");
			}
		} else if (decision.detectFutureSeen) {
			out.append("future still pending at report time");
		} else {
			out.append("detectVersion did not return a future (exception thrown, see ViaFabric log)");
		}
		return out.toString();
	}

	private static String plainFallback(AutoDecision decision) {
		if (!decision.blockedChecked || !decision.supportedChecked) {
			return "unknown (checks not fully observed)";
		}
		boolean blocked = decision.blocked;
		boolean unsupported = !decision.supported;
		if (!blocked && !unsupported) {
			return "none";
		}
		if (blocked && unsupported) {
			return "yes (address force-disabled and candidate not supported)";
		}
		return blocked
				? "yes (address force-disabled, candidate ignored)"
				: "yes (candidate not supported by ViaVersion, candidate ignored)";
	}

	private static String plainVerdict(AutoDecision decision) {
		VersionInfo candidate = decision.candidateServerVersion;
		VersionInfo finalVersion = decision.finalVersion;
		if (!decision.blockedChecked || !decision.supportedChecked || finalVersion == null) {
			return "diagnostic capture was incomplete (blocked check observed: "
					+ plainYesNo(decision.blockedChecked, decision.blocked)
					+ ", support check observed: " + plainYesNo(decision.supportedChecked, decision.supported)
					+ ", final version: " + plainVersion(finalVersion) + ").";
		}

		boolean noCandidate = candidate == null || candidate.protocol() == -2;
		boolean fallback = decision.blocked || !decision.supported;
		if (!fallback) {
			return "auto-detection returned " + plainVersion(candidate)
					+ " and ViaVersion supports translating to it, so ViaFabric connected as "
					+ plainVersion(finalVersion)
					+ ". If the server still reports a mismatch, its status response version differs from the version it actually accepts.";
		}
		if (decision.blocked) {
			if (noCandidate) {
				return "auto-detection gave no usable version (server version stayed at -2/unknown) and the address is force-disabled, so ViaFabric fell back to the client's own protocol "
						+ plainVersion(finalVersion) + ".";
			}
			return "auto-detection returned " + plainVersion(candidate)
					+ ", but the address is force-disabled, so ViaFabric fell back to the client's own protocol "
					+ plainVersion(finalVersion) + ".";
		}
		if (noCandidate) {
			return "auto-detection gave no usable version, so the server version stayed unknown (-2), ViaVersion considered it unsupported and ViaFabric fell back to the client's own protocol "
					+ plainVersion(finalVersion)
					+ ". The server rejected that protocol, so the status query most likely failed/timed out or returned no version.";
		}
		if (!candidate.known()) {
			return "auto-detection returned " + plainVersion(candidate)
					+ ", but ViaVersion does not know that protocol version, so it could not be translated; ViaFabric fell back to the client's own protocol "
					+ plainVersion(finalVersion) + ".";
		}
		return "auto-detection returned " + plainVersion(candidate)
				+ ", but ViaVersion has no translation path to it, so ViaFabric fell back to the client's own protocol "
				+ plainVersion(finalVersion) + ".";
	}
}
