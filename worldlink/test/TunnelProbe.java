package eu.codeflash.naviramenus;

/** Startet den Tunnel der Mod ohne Minecraft: <Adresse> <Name> <Port der Welt>. Endet mit der Eingabe. */
public final class TunnelProbe {
	public static void main(String[] args) throws Exception {
		Tunnel tunnel = new Tunnel(Tunnel.Address.parse(args[0]), args[1], 0, Integer.parseInt(args[2]), serverId -> System.out.println("join " + serverId), new Tunnel.Listener() {
			@Override
			public void online(String address) {
				System.out.println("online " + address);
			}

			@Override
			public void waiting() {
				System.out.println("waiting");
			}

			@Override
			public void failed(Tunnel.Problem problem) {
				System.out.println("failed " + problem);
			}
		});
		tunnel.start();

		while (System.in.read() >= 0) { }

		tunnel.stop();
		Thread.sleep(500);
	}
}
