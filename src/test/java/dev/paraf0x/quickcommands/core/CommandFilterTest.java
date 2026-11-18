package dev.paraf0x.quickcommands.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class CommandFilterTest {
    private static Optional<String> k(String s) { return CommandFilter.key(s); }

    @Test void normalizesWhitespaceAndSlash() {
        assertEquals(Optional.of("Warp shop"), k("/Warp  shop "));
        assertEquals(Optional.of("home"), k("home"));
        assertEquals(Optional.empty(), k("/"));
        assertEquals(Optional.empty(), k("   "));
        assertEquals("a b", CommandFilter.normalize("/  a \t b "));
    }

    @Test void authRootsNeverCounted() {
        assertEquals(Optional.empty(), k("/login secret"));
        assertEquals(Optional.empty(), k("/L x"));
        assertEquals(Optional.empty(), k("/authme:login x"));
        assertEquals(Optional.empty(), k("/2fa 123"));
        assertEquals(Optional.empty(), k("/register a a"));
        assertEquals(Optional.empty(), k("/changepw a b"));
    }

    @Test void moreAuthAliasesNeverCounted() {
        for (String r : new String[] {"log", "cp", "changepass", "unregister", "unreg", "logar", "registrar"}) {
            assertEquals(Optional.empty(), k("/" + r + " secret"), r);
            assertEquals(Optional.empty(), k("/authme:" + r + " secret"), r);
        }
    }

    @Test void moreMessageAliasesMasked() {
        for (String r : new String[] {"emsg", "etell", "ewhisper", "epm", "teammsg", "tm"}) {
            assertEquals(Optional.of(r + " Steve {text}"), k("/" + r + " Steve hello there"), r);
        }
        assertEquals(Optional.of("er {text}"), k("/er on my way"));
        assertEquals(Optional.of("ereply {text}"), k("/ereply on my way"));
    }

    @Test void messageRootsKeepFirstArgument() {
        assertEquals(Optional.of("msg Steve {text}"), k("/msg Steve hey where are you"));
        assertEquals(Optional.of("essentials:msg Bob {text}"), k("/essentials:msg Bob hi"));
        assertEquals(Optional.of("msg Steve"), k("/msg Steve"));
        assertEquals(Optional.of("msg"), k("/msg"));
    }

    @Test void replyAndMail() {
        assertEquals(Optional.of("r {text}"), k("/r on my way"));
        assertEquals(Optional.of("r"), k("/r"));
        assertEquals(Optional.of("mail send Steve {text}"), k("/mail send Steve hello there"));
        assertEquals(Optional.of("mail read"), k("/mail read"));
        assertEquals(Optional.of("mail send Steve"), k("/mail send Steve"));
    }

    @Test void caseNamespaceAndOddInput() {
        assertEquals(Optional.of("MSG Steve {text}"), k("/MSG Steve hi"));
        assertEquals(Optional.of("Essentials:TELL Bob {text}"), k("/Essentials:TELL Bob x"));
        assertEquals(Optional.of("ns:reply {text}"), k("/ns:reply x"));
        assertEquals(Optional.of("ns:mail send A {text}"), k("/ns:mail send A hi"));
        assertEquals(Optional.of("MAIL SEND A {text}"), k("/MAIL SEND A hi"));
        assertEquals(Optional.empty(), k("//login x"));
        assertEquals(Optional.empty(), k("/login\tpw"));
        assertEquals(Optional.empty(), k("/a:b:login x"));
    }

    @Test void mailVariants() {
        assertEquals(Optional.of("mail sendall {text}"), k("/mail sendall hello all"));
        assertEquals(Optional.of("mail sendtemp Bob 1d {text}"), k("/mail sendtemp Bob 1d see you"));
        assertEquals(Optional.of("mail sendtempall 2h {text}"), k("/mail sendtempall 2h news here"));
        assertEquals(Optional.of("mail sendall"), k("/mail sendall"));
        assertEquals(Optional.of("mail sendtemp Bob 1d"), k("/mail sendtemp Bob 1d"));
    }
}
