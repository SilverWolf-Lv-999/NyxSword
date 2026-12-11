package io.github.seraphina.nyx.sys.utility;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarFile;

public final class JvmArgumentUtility {
    public static List<String> restartArguments(String commandLine, Map<String, String> environment, String agent) throws IOException {
        List<String> command = parseWindows(commandLine);
        List<String> source = new ArrayList<>(parseJava(environment.getOrDefault("JAVA_TOOL_OPTIONS", ""), false));
        source.addAll(parseJava(environment.getOrDefault("JDK_JAVA_OPTIONS", ""), false));
        source.addAll(command.subList(1, command.size()));
        List<String> arguments = new ArrayList<>();
        boolean expand = true;
        boolean operand = false;
        int expandedUntil = -1;
        for (int index = 0; index < source.size(); index++) {
            String argument = source.get(index);
            if (expand && index >= expandedUntil) {
                if (argument.equals("--disable-@files")) {
                    expand = false;
                    continue;
                }
                if (argument.startsWith("@@")) {
                    argument = argument.substring(1);
                } else if (argument.startsWith("@") && argument.length() > 1) {
                    List<String> contents = parseJava(Files.readString(Path.of(argument.substring(1)),
                            Charset.forName(System.getProperty("native.encoding", Charset.defaultCharset().name()))), true);
                    source.remove(index);
                    source.addAll(index, contents);
                    expandedUntil = index + contents.size();
                    index--;
                    continue;
                }
            }
            if (operand) {
                arguments.add(argument);
                operand = false;
                continue;
            }
            if (!argument.startsWith("-") || argument.equals("-jar") || argument.equals("-m")
                    || argument.equals("--module") || argument.startsWith("--module=")) {
                for (String option : parseJava(environment.getOrDefault("_JAVA_OPTIONS", ""), false)) {
                    if (!isAgentOption(option)) {
                        arguments.add(option);
                    }
                }
                arguments.add(agent);
                if (argument.equals("-jar") && index + 2 < source.size()) {
                    try (JarFile jar = new JarFile(source.get(index + 1))) {
                        if (jar.getManifest() != null && "oolloo.jlw.Wrapper".equals(
                                jar.getManifest().getMainAttributes().getValue(Attributes.Name.MAIN_CLASS))) {
                            arguments.addAll(source.subList(index + 2, source.size()));
                            return arguments;
                        }
                    }
                }
                arguments.add(argument);
                arguments.addAll(source.subList(index + 1, source.size()));
                return arguments;
            }
            if (!isAgentOption(argument)) {
                arguments.add(argument);
                operand = switch (argument) {
                    case "-cp", "-classpath", "--class-path", "-p", "--module-path", "--upgrade-module-path",
                         "--add-modules", "--limit-modules", "--add-reads", "--add-exports", "--add-opens",
                         "--patch-module", "--enable-native-access", "--source", "--describe-module", "-d" -> true;
                    default -> false;
                };
            }
        }
        throw new IllegalArgumentException("Missing Java launch target");
    }

    public static List<String> parseWindows(String commandLine) {
        List<String> arguments = new ArrayList<>();
        StringBuilder argument = new StringBuilder();
        boolean quoted = false;
        boolean started = false;
        for (int index = 0; index < commandLine.length(); index++) {
            char character = commandLine.charAt(index);
            if ((character == ' ' || character == '\t') && !quoted) {
                if (started) {
                    arguments.add(argument.toString());
                    argument.setLength(0);
                    started = false;
                }
                continue;
            }
            started = true;
            int slashes = 0;
            while (character == '\\') {
                slashes++;
                if (++index == commandLine.length()) {
                    break;
                }
                character = commandLine.charAt(index);
            }
            if (index < commandLine.length() && character == '"') {
                argument.append("\\".repeat(slashes / 2));
                if (slashes % 2 != 0) {
                    argument.append('"');
                } else if (quoted && index + 1 < commandLine.length() && commandLine.charAt(index + 1) == '"') {
                    argument.append('"');
                    index++;
                } else {
                    quoted = !quoted;
                }
            } else {
                argument.append("\\".repeat(slashes));
                if (slashes != 0) {
                    index--;
                } else if (index < commandLine.length()) {
                    argument.append(character);
                }
            }
        }
        if (started) {
            arguments.add(argument.toString());
        }
        return arguments;
    }

    public static List<String> parseJava(String content, boolean argumentFile) {
        List<String> arguments = new ArrayList<>();
        StringBuilder argument = new StringBuilder();
        char quote = 0;
        boolean started = false;
        for (int index = 0; index < content.length(); index++) {
            char character = content.charAt(index);
            if (argumentFile && character == '#' && quote == 0) {
                argument.setLength(0);
                started = false;
                while (index + 1 < content.length() && content.charAt(index + 1) != '\n' && content.charAt(index + 1) != '\r') {
                    index++;
                }
            } else if (argumentFile && character == '\\' && quote != 0 && index + 1 < content.length()) {
                character = content.charAt(++index);
                if (character == '\n' || character == '\r') {
                    while (index + 1 < content.length() && Character.isWhitespace(content.charAt(index + 1))) {
                        index++;
                    }
                } else {
                    argument.append(switch (character) {
                        case 'n' -> '\n';
                        case 'r' -> '\r';
                        case 't' -> '\t';
                        case 'f' -> '\f';
                        default -> character;
                    });
                }
            } else if (character == quote) {
                quote = 0;
            } else if ((character == '\'' || character == '"') && quote == 0) {
                quote = character;
                started = true;
            } else if (Character.isWhitespace(character) && (quote == 0 || argumentFile && (character == '\n' || character == '\r'))) {
                if (started) {
                    arguments.add(argument.toString());
                    argument.setLength(0);
                    started = false;
                }
                quote = 0;
            } else {
                argument.append(character);
                started = true;
            }
        }
        if (quote != 0 && !argumentFile) {
            throw new IllegalArgumentException("Unmatched quote in Java environment options");
        }
        if (started) {
            arguments.add(argument.toString());
        }
        return arguments;
    }

    private static boolean isAgentOption(String argument) {
        return argument.startsWith("-javaagent:") || argument.startsWith("-agentlib:")
                || argument.startsWith("-agentpath:") || argument.startsWith("-agentmain")
                || argument.startsWith("-Xrun") || argument.equals("-Xdebug");
    }
}
