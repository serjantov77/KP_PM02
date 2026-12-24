package com.educationplatform.controller.student;

import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Heading;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

final class LessonMarkup {
    private static final Parser PARSER = Parser.builder().build();
    private static final HtmlRenderer HTML = HtmlRenderer.builder().escapeHtml(true).sanitizeUrls(true).build();

    private LessonMarkup() {}

    static String render(String text) {
        Node document = PARSER.parse(text);
        document.accept(new AbstractVisitor() {
            @Override
            public void visit(Heading heading) {
                heading.setLevel(Math.min(6, Math.max(3, heading.getLevel() + 1)));
                visitChildren(heading);
            }

            @Override
            public void visit(Link link) {
                unwrap(link);
            }

            @Override
            public void visit(Image image) {
                unwrap(image);
            }

            private void unwrap(Node node) {
                visitChildren(node);
                while (node.getFirstChild() != null) node.insertBefore(node.getFirstChild());
                node.unlink();
            }
        });
        return HTML.render(document);
    }
}
