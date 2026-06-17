package com.github.monodula.maven.analyzer;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public final class ModulePomReader {

    private ModulePomReader() {}

    public static ModulePomModel read(File pomFile) throws PomReadException {
        if (pomFile == null || !pomFile.isFile()) {
            throw new PomReadException("pom file not found: " + pomFile);
        }
        try {
            var doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(pomFile);
            doc.getDocumentElement().normalize();

            String projectGroupId = directChildText(doc.getDocumentElement(), "groupId");
            String parentGroupId = null;
            Node parentNode = directChildElement(doc.getDocumentElement(), "parent");
            if (parentNode != null) {
                parentGroupId = directChildText(parentNode, "groupId");
            }
            String artifactId = directChildText(doc.getDocumentElement(), "artifactId");
            if (artifactId == null || artifactId.isBlank()) {
                throw new PomReadException("missing artifactId in " + pomFile.getAbsolutePath());
            }

            Node depsBlock = directChildElement(doc.getDocumentElement(), "dependencies");
            List<ModulePomDependency> dependencies = new ArrayList<>();
            if (depsBlock != null) {
                NodeList children = depsBlock.getChildNodes();
                for (int i = 0; i < children.getLength(); i++) {
                    Node child = children.item(i);
                    if (child.getNodeType() != Node.ELEMENT_NODE
                            || !"dependency".equals(child.getNodeName())) {
                        continue;
                    }
                    String depGroupId = directChildText(child, "groupId");
                    String depArtifactId = directChildText(child, "artifactId");
                    if (depArtifactId == null || depArtifactId.isBlank()) {
                        continue;
                    }
                    String resolvedGroupId =
                            resolveGroupId(depGroupId, projectGroupId, parentGroupId);
                    boolean explicitVersion = directChildElement(child, "version") != null;
                    dependencies.add(
                            new ModulePomDependency(
                                    resolvedGroupId, depArtifactId, explicitVersion));
                }
            }
            return new ModulePomModel(artifactId, List.copyOf(dependencies));
        } catch (PomReadException e) {
            throw e;
        } catch (Exception e) {
            throw new PomReadException("failed to parse pom.xml: " + pomFile.getAbsolutePath(), e);
        }
    }

    static String resolveGroupId(String depGroupId, String projectGroupId, String parentGroupId) {
        if (depGroupId != null && !depGroupId.isBlank()) {
            return depGroupId;
        }
        if (projectGroupId != null && !projectGroupId.isBlank()) {
            return projectGroupId;
        }
        if (parentGroupId != null && !parentGroupId.isBlank()) {
            return parentGroupId;
        }
        return "";
    }

    private static Node directChildElement(Node parent, String name) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE && name.equals(child.getNodeName())) {
                return child;
            }
        }
        return null;
    }

    private static String directChildText(Node parent, String name) {
        Node element = directChildElement(parent, name);
        if (element == null) {
            return null;
        }
        String text = element.getTextContent();
        return text == null ? null : text.trim();
    }
}
