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

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.java.Assertions.mavenProject;
import static org.openrewrite.java.Assertions.srcMainJava;
import static org.openrewrite.maven.Assertions.pomXml;

class UpgradeNetty_4_1_to_4_2Test implements RewriteTest {
    @Override
    public void defaults(RecipeSpec spec) {
        spec
          .recipeFromResource(
            "/META-INF/rewrite/netty-4_1_to_4_2.yml",
            "org.openrewrite.netty.UpgradeNetty_4_1_to_4_2")
          .parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
            "netty-incubator-transport-classes-io_uring-0.0.26"));
    }

    @DocumentExample
    @Test
    void changeType() {
        rewriteRun(
          //language=java
          java(
            """
              import io.netty.buffer.ByteBuf;
              import io.netty.incubator.channel.uring.IOUring;

              class Test {
                  boolean isAvailable = IOUring.isAvailable();
              }
              """,
            """
              import io.netty.buffer.ByteBuf;
              import io.netty.channel.uring.IoUring;

              class Test {
                  boolean isAvailable = IoUring.isAvailable();
              }
              """
          )
        );
    }

    @Test
    void replaceEventLoopGroupAsPartOfUpgrade() {
        rewriteRun(
          spec -> spec.parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
            "netty-common-4",
            "netty-transport-4",
            "netty-transport-classes-epoll")),
          //language=java
          java(
            """
              import io.netty.channel.EventLoopGroup;
              import io.netty.channel.epoll.Epoll;
              import io.netty.channel.epoll.EpollEventLoopGroup;
              import io.netty.channel.nio.NioEventLoopGroup;

              class Test {
                  EventLoopGroup group = Epoll.isAvailable() ? new EpollEventLoopGroup(4) : new NioEventLoopGroup(4);
              }
              """,
            """
              import io.netty.channel.EventLoopGroup;
              import io.netty.channel.MultiThreadIoEventLoopGroup;
              import io.netty.channel.epoll.Epoll;
              import io.netty.channel.epoll.EpollIoHandler;
              import io.netty.channel.nio.NioIoHandler;

              class Test {
                  EventLoopGroup group = Epoll.isAvailable() ? new MultiThreadIoEventLoopGroup(4, EpollIoHandler.newFactory()) : new MultiThreadIoEventLoopGroup(4, NioIoHandler.newFactory());
              }
              """
          )
        );
    }

    @Test
    void changeDependency() {
        rewriteRun(
          pomXml(
            //language=xml
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>org.example</groupId>
                  <artifactId>example</artifactId>
                  <version>1.0.0</version>
                  <dependencies>
                      <dependency>
                          <groupId>io.netty</groupId>
                          <artifactId>netty-buffer</artifactId>
                          <version>4.1.100.Final</version>
                      </dependency>
                      <dependency>
                          <groupId>io.netty.incubator</groupId>
                          <artifactId>netty-incubator-transport-classes-io_uring</artifactId>
                          <version>0.0.26.Final</version>
                      </dependency>
                      <dependency>
                          <groupId>io.netty.incubator</groupId>
                          <artifactId>netty-incubator-transport-native-io_uring</artifactId>
                          <version>0.0.26.Final</version>
                          <classifier>linux-aarch_64</classifier>
                      </dependency>
                  </dependencies>
              </project>
              """,
            spec -> spec.after(pom -> assertThat(pom)
              .describedAs("Expected library version 4.2.x")
              .containsPattern("4\\.2\\.\\d+\\.Final")
              .doesNotContainPattern("4\\.1\\.\\d+\\.Final")
              .doesNotContain("incubator")
              .doesNotContain("0.0.26")
              .contains("netty-transport-classes-io_uring")
              .contains("netty-transport-native-io_uring")
              .contains("<classifier>linux-aarch_64</classifier>")
              .contains("netty-buffer")
              .actual()))
        );
    }

    @Test
    void changeQuicAndHttp3Packages() {
        rewriteRun(
          spec -> spec.parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
            "netty-incubator-codec-classes-quic",
            "netty-incubator-codec-http3")),
          //language=java
          java(
            """
              import io.netty.incubator.codec.http3.Http3;
              import io.netty.incubator.codec.quic.Quic;
              import io.netty.incubator.codec.quic.QuicSslContext;
              import io.netty.incubator.codec.quic.QuicSslContextBuilder;

              class Test {
                  boolean isAvailable = Quic.isAvailable();
                  QuicSslContext context = QuicSslContextBuilder.forClient()
                          .applicationProtocols(Http3.supportedApplicationProtocols())
                          .build();
              }
              """,
            """
              import io.netty.handler.codec.http3.Http3;
              import io.netty.handler.codec.quic.Quic;
              import io.netty.handler.codec.quic.QuicSslContext;
              import io.netty.handler.codec.quic.QuicSslContextBuilder;

              class Test {
                  boolean isAvailable = Quic.isAvailable();
                  QuicSslContext context = QuicSslContextBuilder.forClient()
                          .applicationProtocols(Http3.supportedApplicationProtocols())
                          .build();
              }
              """
          )
        );
    }

    @Test
    void changeQuicAndHttp3Dependencies() {
        rewriteRun(
          pomXml(
            //language=xml
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>org.example</groupId>
                  <artifactId>example</artifactId>
                  <version>1.0.0</version>
                  <dependencies>
                      <dependency>
                          <groupId>io.netty.incubator</groupId>
                          <artifactId>netty-incubator-codec-classes-quic</artifactId>
                          <version>0.0.75.Final</version>
                      </dependency>
                      <dependency>
                          <groupId>io.netty.incubator</groupId>
                          <artifactId>netty-incubator-codec-native-quic</artifactId>
                          <version>0.0.75.Final</version>
                          <classifier>linux-x86_64</classifier>
                      </dependency>
                      <dependency>
                          <groupId>io.netty.incubator</groupId>
                          <artifactId>netty-incubator-codec-http3</artifactId>
                          <version>0.0.30.Final</version>
                      </dependency>
                  </dependencies>
              </project>
              """,
            spec -> spec.after(pom -> assertThat(pom)
              .containsPattern("4\\.2\\.\\d+\\.Final")
              .doesNotContain("incubator")
              .doesNotContain("<version>0.0.")
              .contains("<artifactId>netty-codec-classes-quic</artifactId>")
              .contains("<artifactId>netty-codec-native-quic</artifactId>")
              .contains("<classifier>linux-x86_64</classifier>")
              .contains("<artifactId>netty-codec-http3</artifactId>")
              .actual()))
        );
    }

    @Test
    void changeQuicDependencyFromBeforeClassesAndNativeSplit() {
        rewriteRun(
          pomXml(
            //language=xml
            """
              <project>
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>org.example</groupId>
                  <artifactId>example</artifactId>
                  <version>1.0.0</version>
                  <dependencies>
                      <dependency>
                          <groupId>io.netty.incubator</groupId>
                          <artifactId>netty-incubator-codec-quic</artifactId>
                          <version>0.0.20.Final</version>
                          <classifier>linux-x86_64</classifier>
                      </dependency>
                  </dependencies>
              </project>
              """,
            spec -> spec.after(pom -> assertThat(pom)
              .containsPattern("4\\.2\\.\\d+\\.Final")
              .doesNotContain("incubator")
              .doesNotContain("0.0.20")
              .contains("<artifactId>netty-codec-native-quic</artifactId>")
              .contains("<classifier>linux-x86_64</classifier>")
              .actual()))
        );
    }

    @Test
    void addQuicClassesWhenNettyBomLimitsNativeQuicToRuntime() {
        rewriteRun(
          spec -> spec.parser(JavaParser.fromJavaVersion().classpathFromResources(new InMemoryExecutionContext(),
            "netty-incubator-codec-classes-quic")),
          mavenProject("example",
            pomXml(
              //language=xml
              """
                <project>
                    <modelVersion>4.0.0</modelVersion>
                    <groupId>org.example</groupId>
                    <artifactId>example</artifactId>
                    <version>1.0.0</version>
                    <dependencyManagement>
                        <dependencies>
                            <dependency>
                                <groupId>io.netty</groupId>
                                <artifactId>netty-bom</artifactId>
                                <version>4.1.117.Final</version>
                                <type>pom</type>
                                <scope>import</scope>
                            </dependency>
                        </dependencies>
                    </dependencyManagement>
                    <dependencies>
                        <dependency>
                            <groupId>io.netty.incubator</groupId>
                            <artifactId>netty-incubator-codec-native-quic</artifactId>
                            <version>0.0.75.Final</version>
                            <classifier>linux-x86_64</classifier>
                        </dependency>
                    </dependencies>
                </project>
                """,
              spec -> spec.after(pom -> assertThat(pom)
                .doesNotContain("incubator")
                .contains("<artifactId>netty-codec-classes-quic</artifactId>")
                .contains("<artifactId>netty-codec-native-quic</artifactId>")
                .contains("<classifier>linux-x86_64</classifier>")
                .actual())
            ),
            srcMainJava(
              //language=java
              java(
                """
                  import io.netty.incubator.codec.quic.Quic;

                  class Test {
                      boolean isAvailable = Quic.isAvailable();
                  }
                  """,
                """
                  import io.netty.handler.codec.quic.Quic;

                  class Test {
                      boolean isAvailable = Quic.isAvailable();
                  }
                  """
              )
            )
          )
        );
    }
}
