/*
 * Copyright 2025 the original author or authors.
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * https://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.openrewrite.java.netty;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class UpgradeNetty_3_2_to_4_1Test implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec
                .recipeFromResource(
                        "/META-INF/rewrite/netty-3_2_to_4_1.yml",
                        "org.openrewrite.netty.UpgradeNetty_3_2_to_4_1")
                .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
                        "netty-3"));
    }

    @DocumentExample
    @Test
    void changeMethodSignature() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.jboss.netty.channel.ChannelHandlerContext;
                                import org.jboss.netty.channel.ChannelStateEvent;

                                class Test {
                                    	public void channelOpen(ChannelHandlerContext ctx, ChannelStateEvent e) throws Exception {}
                                }
                                """,
                        """
                                import io.netty.channel.ChannelHandlerContext;

                                class Test {
                                    	public void channelActive(ChannelHandlerContext ctx) throws Exception {}
                                }
                                """
                )
        );
    }

    @Test
    void changeMessageReceivedToChannelRead() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.jboss.netty.channel.ChannelHandlerContext;
                                import org.jboss.netty.channel.MessageEvent;

                                class Test {
                                    public void messageReceived(ChannelHandlerContext ctx, MessageEvent e) throws Exception {
                                    }
                                }
                                """,
                        """
                                import io.netty.channel.ChannelHandlerContext;

                                class Test {
                                    public void channelRead(ChannelHandlerContext ctx, Object e) throws Exception {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void replaceChannelPipelineCoverageAnnotation() {
        rewriteRun(
                //language=java
                java(
                        """
                                @org.jboss.netty.channel.ChannelPipelineCoverage(org.jboss.netty.channel.ChannelPipelineCoverage.ONE)
                                class Test {
                                }
                                """,
                        """
                                import io.netty.channel.ChannelHandler;

                                @ChannelHandler.Sharable
                                class Test {
                                }
                                """
                )
        );
    }
}
