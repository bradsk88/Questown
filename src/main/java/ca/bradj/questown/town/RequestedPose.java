package ca.bradj.questown.town;

/** A pose a job asks of a villager: lying, standing, or sitting on a seat. */
public sealed interface RequestedPose permits PoseInPlace, SeatedPose {
}
