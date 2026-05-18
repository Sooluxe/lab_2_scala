ThisBuild / scalaVersion := "3.3.3"
ThisBuild / version      := "0.1.0"

lazy val root = (project in file("."))
  .settings(
    name := "robot-tagless-final",
    libraryDependencies ++= Seq(
    ),
    javacOptions ++= Seq("-encoding", "UTF-8"),
    scalacOptions ++= Seq("-encoding", "UTF-8"),
    Compile / run / fork := true,
    Compile / run / connectInput := true,
  )
