import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public class IocSignieren {
    private static final String FORMAT = "vigil-ioc/1";
    private static final Pattern PAKET = Pattern.compile("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+");
    private static final Pattern SHA256 = Pattern.compile("[0-9a-fA-F]{64}");
    private static final Base64.Encoder BASE64 = Base64.getEncoder();
    private static final Base64.Decoder LESEN = Base64.getMimeDecoder();

    private record Indikator(String art, String wert, String beschreibung) {}

    public static void main(String[] args) {
        try {
            if (args.length == 0) throw new IllegalArgumentException(gebrauch());
            switch (args[0]) {
                case "keygen" -> {
                    require(args.length == 3, gebrauch());
                    keygen(Path.of(args[1]), Path.of(args[2]));
                }
                case "sign" -> {
                    require(args.length >= 6, gebrauch());
                    sign(args);
                }
                case "fingerprint" -> {
                    require(args.length == 2, gebrauch());
                    System.out.println(fingerabdruck(oeffentlich(Path.of(args[1]))));
                }
                default -> throw new IllegalArgumentException(gebrauch());
            }
        } catch (Exception e) {
            System.err.println("Fehler: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void keygen(Path privatDatei, Path oeffentlichDatei) throws Exception {
        require(!privatDatei.toAbsolutePath().normalize().equals(oeffentlichDatei.toAbsolutePath().normalize()),
            "Private und öffentliche Datei müssen verschieden sein");
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair paar = generator.generateKeyPair();
        String privat = BASE64.encodeToString(paar.getPrivate().getEncoded());
        String oeffentlich = BASE64.encodeToString(paar.getPublic().getEncoded());
        schreibenNeu(privatDatei, privat, "rw-------");
        schreibenNeu(oeffentlichDatei, oeffentlich, "rw-r--r--");
        System.out.println(oeffentlich);
        System.out.println("SHA-256: " + fingerabdruck(paar.getPublic()));
    }

    private static void sign(String[] args) throws Exception {
        PrivateKey privat = privat(Path.of(args[1]));
        PublicKey oeffentlich = oeffentlich(Path.of(args[2]));
        long serie = Long.parseLong(args[3]);
        long gueltigBis = Long.parseLong(args[4]);
        require(serie > 0, "Seriennummer muss positiv sein");
        require(gueltigBis > System.currentTimeMillis(), "Gültigkeitsende muss in der Zukunft liegen");
        Path ziel = Path.of(args[5]);
        List<Indikator> indikatoren = new ArrayList<>();
        for (int i = 6; i < args.length; i++) indikatoren.add(indikator(args[i]));
        validieren(indikatoren);
        String nutzlast = nutzlast(serie, gueltigBis, indikatoren);
        byte[] eingabe = nutzlast.getBytes(StandardCharsets.UTF_8);
        byte[] signatur = signieren(privat, eingabe);
        require(pruefen(oeffentlich, eingabe, signatur), "Schlüsselpaar passt nicht zusammen");
        String datei = nutzlast.substring(0, nutzlast.length() - 1) +
            ",\"signatur\":\"" + BASE64.encodeToString(signatur) + "\"}";
        schreibenNeu(ziel, datei, "rw-r--r--");
        System.out.println("SHA-256: " + fingerabdruck(oeffentlich));
        System.out.println(ziel.toAbsolutePath());
    }

    private static Indikator indikator(String text) {
        int doppelpunkt = text.indexOf(':');
        require(doppelpunkt > 0, "Indikator: " + text);
        int gleich = text.indexOf('=', doppelpunkt);
        String art = text.substring(0, doppelpunkt);
        String wert = text.substring(doppelpunkt + 1, gleich >= 0 ? gleich : text.length());
        String beschreibung = gleich >= 0 ? text.substring(gleich + 1) : "";
        String name = switch (art) {
            case "paket" -> "PAKET";
            case "signatur" -> "SIGNATUR_SHA256";
            default -> throw new IllegalArgumentException("Unbekannte Indikatorart: " + art);
        };
        return new Indikator(name, wert, beschreibung);
    }

    private static void validieren(List<Indikator> indikatoren) {
        require(indikatoren.size() <= 5_000, "Höchstens 5000 Indikatoren");
        Set<String> gesehen = new HashSet<>();
        for (Indikator i : indikatoren) {
            require(i.beschreibung().length() <= 160, "Beschreibung zu lang");
            require(i.beschreibung().chars().noneMatch(Character::isISOControl), "Steuerzeichen in Beschreibung");
            boolean gueltig = i.art().equals("PAKET")
                ? i.wert().length() <= 255 && PAKET.matcher(i.wert()).matches()
                : SHA256.matcher(i.wert()).matches();
            require(gueltig, "Ungültiger Indikator: " + i.art() + ":" + i.wert());
            String schluessel = i.art() + ":" + (i.art().equals("PAKET") ? i.wert() : i.wert().toLowerCase());
            require(gesehen.add(schluessel), "Doppelter Indikator: " + schluessel);
        }
    }

    private static String nutzlast(long serie, long gueltigBis, List<Indikator> indikatoren) {
        StringBuilder json = new StringBuilder();
        json.append("{\"format\":\"").append(FORMAT).append("\",\"serie\":").append(serie)
            .append(",\"gueltigBisWandMs\":").append(gueltigBis).append(",\"indikatoren\":[");
        for (int i = 0; i < indikatoren.size(); i++) {
            Indikator indikator = indikatoren.get(i);
            if (i > 0) json.append(',');
            json.append("{\"art\":\"").append(indikator.art()).append("\",\"wert\":")
                .append(quote(indikator.wert())).append(",\"beschreibung\":")
                .append(quote(indikator.beschreibung())).append('}');
        }
        return json.append("]}").toString();
    }

    private static String quote(String text) {
        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (c < 0x20) json.append(String.format("\\u%04x", (int) c));
                    else json.append(c);
                }
            }
        }
        return json.append('"').toString();
    }

    private static PrivateKey privat(Path datei) throws Exception {
        byte[] der = LESEN.decode(Files.readString(datei, StandardCharsets.UTF_8));
        return KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private static PublicKey oeffentlich(Path datei) throws Exception {
        byte[] der = LESEN.decode(Files.readString(datei, StandardCharsets.UTF_8));
        return KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(der));
    }

    private static byte[] signieren(PrivateKey privat, byte[] eingabe) throws Exception {
        Signature signatur = Signature.getInstance("SHA256withECDSA");
        signatur.initSign(privat);
        signatur.update(eingabe);
        return signatur.sign();
    }

    private static boolean pruefen(PublicKey oeffentlich, byte[] eingabe, byte[] signatur) throws Exception {
        Signature pruefung = Signature.getInstance("SHA256withECDSA");
        pruefung.initVerify(oeffentlich);
        pruefung.update(eingabe);
        return pruefung.verify(signatur);
    }

    private static String fingerabdruck(PublicKey schluessel) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(schluessel.getEncoded());
        StringBuilder text = new StringBuilder();
        for (byte b : hash) text.append(String.format("%02x", b));
        return text.toString();
    }

    private static void schreibenNeu(Path datei, String text, String rechte) throws Exception {
        Path absolut = datei.toAbsolutePath();
        if (absolut.getParent() != null) Files.createDirectories(absolut.getParent());
        Files.createFile(absolut, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(rechte)));
        try {
            Files.writeString(absolut, text, StandardCharsets.UTF_8,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (Exception e) {
            Files.deleteIfExists(absolut);
            throw e;
        }
    }

    private static void require(boolean bedingung, String nachricht) {
        if (!bedingung) throw new IllegalArgumentException(nachricht);
    }

    private static String gebrauch() {
        return "Aufruf: keygen <privat> <oeffentlich> | " +
            "sign <privat> <oeffentlich> <serie> <gueltigBisEpochMs> <ausgabe.json> " +
            "[paket:name=Text | signatur:hex=Text]… | fingerprint <oeffentlich>";
    }
}
