scalaVersion := "3.3.1"

name := "fp-lab2-robot-tf"

libraryDependencies ++= Seq(
  "org.typelevel" %% "cats-core"   % "2.10.0",
  "org.typelevel" %% "cats-effect" % "3.5.4"
)

scalacOptions ++= Seq(
  "-Wunused:imports",
  "-deprecation",
  "-feature"
)
