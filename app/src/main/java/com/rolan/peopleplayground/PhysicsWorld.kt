package com.rolan.peopleplayground

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal class PhysicsParticle(
    var x: Float,
    var y: Float,
    val radius: Float,
    var oldX: Float = x,
    var oldY: Float = y,
    val weight: Float = 1f
)

internal data class DistanceConstraint(
    val a: PhysicsParticle,
    val b: PhysicsParticle,
    val length: Float,
    val stiffness: Float = 1f
)

internal data class Ragdoll(
    val points: List<PhysicsParticle>,
    val bones: List<Pair<PhysicsParticle, PhysicsParticle>>
)

internal data class BoxBody(val points: List<PhysicsParticle>)
internal data class Platform(val left: Float, val right: Float, val y: Float)

internal class PhysicsWorld {
    private val particles = mutableListOf<PhysicsParticle>()
    private val constraints = mutableListOf<DistanceConstraint>()
    val ragdolls = mutableListOf<Ragdoll>()
    val crates = mutableListOf<BoxBody>()
    val balls = mutableListOf<PhysicsParticle>()
    val platforms = mutableListOf<Platform>()

    private var groundY = 700f
    private var worldWidth = 1200f
    private val gravity = 1450f

    fun setBounds(width: Float, floorY: Float) {
        worldWidth = max(1f, width)
        groundY = floorY
    }

    fun spawnRagdoll(cx: Float, cy: Float) {
        val scale = 1f
        fun p(dx: Float, dy: Float, r: Float): PhysicsParticle {
            val item = PhysicsParticle(cx + dx * scale, cy + dy * scale, r * scale)
            particles += item
            return item
        }

        val head = p(0f, -72f, 15f)
        val chest = p(0f, -35f, 11f)
        val pelvis = p(0f, 3f, 12f)
        val leftElbow = p(-27f, -40f, 7f)
        val leftHand = p(-43f, -17f, 7f)
        val rightElbow = p(27f, -40f, 7f)
        val rightHand = p(43f, -17f, 7f)
        val leftKnee = p(-13f, 40f, 8f)
        val leftFoot = p(-18f, 75f, 8f)
        val rightKnee = p(13f, 40f, 8f)
        val rightFoot = p(18f, 75f, 8f)

        val bones = listOf(
            head to chest,
            chest to pelvis,
            chest to leftElbow, leftElbow to leftHand,
            chest to rightElbow, rightElbow to rightHand,
            pelvis to leftKnee, leftKnee to leftFoot,
            pelvis to rightKnee, rightKnee to rightFoot
        )

        for ((a, b) in bones) {
            constraints += DistanceConstraint(a, b, distance(a, b), 0.94f)
        }
        // Keep the torso and hips from folding too sharply.
        constraints += DistanceConstraint(leftElbow, rightElbow, distance(leftElbow, rightElbow), 0.45f)
        constraints += DistanceConstraint(leftKnee, rightKnee, distance(leftKnee, rightKnee), 0.45f)

        ragdolls += Ragdoll(
            listOf(head, chest, pelvis, leftElbow, leftHand, rightElbow, rightHand,
                leftKnee, leftFoot, rightKnee, rightFoot),
            bones
        )
    }

    fun spawnBall(x: Float, y: Float) {
        val ball = PhysicsParticle(x, y, 22f)
        particles += ball
        balls += ball
    }

    fun spawnCrate(x: Float, y: Float) {
        val half = 27f
        val a = PhysicsParticle(x - half, y - half, 5f)
        val b = PhysicsParticle(x + half, y - half, 5f)
        val c = PhysicsParticle(x + half, y + half, 5f)
        val d = PhysicsParticle(x - half, y + half, 5f)
        val corners = listOf(a, b, c, d)
        particles.addAll(corners)
        val pairs = listOf(a to b, b to c, c to d, d to a, a to c, b to d)
        for ((first, second) in pairs) {
            constraints += DistanceConstraint(first, second, distance(first, second), 0.98f)
        }
        crates += BoxBody(corners)
    }

    fun spawnPlatform(x: Float, y: Float) {
        platforms += Platform(x - 100f, x + 100f, y)
    }

    fun clear() {
        particles.clear()
        constraints.clear()
        ragdolls.clear()
        crates.clear()
        balls.clear()
        platforms.clear()
    }

    fun nearestParticle(x: Float, y: Float, maxDistance: Float): PhysicsParticle? {
        var best: PhysicsParticle? = null
        var bestDistance = maxDistance
        for (particle in particles) {
            val d = sqrt((particle.x - x) * (particle.x - x) + (particle.y - y) * (particle.y - y))
            if (d < bestDistance) {
                best = particle
                bestDistance = d
            }
        }
        return best
    }

    fun step(deltaSeconds: Float) {
        val dt = deltaSeconds.coerceIn(0.001f, 0.033f)
        val gravityStep = gravity * dt * dt

        for (particle in particles) {
            val vx = (particle.x - particle.oldX) * 0.992f
            val vy = (particle.y - particle.oldY) * 0.992f
            particle.oldX = particle.x
            particle.oldY = particle.y
            particle.x += vx
            particle.y += vy + gravityStep
            particle.x = particle.x.coerceIn(particle.radius, worldWidth - particle.radius)
        }

        repeat(9) {
            for (joint in constraints) solve(joint)
            collideGroups()
            resolveFloorAndPlatforms()
        }
    }

    private fun solve(joint: DistanceConstraint) {
        val dx = joint.b.x - joint.a.x
        val dy = joint.b.y - joint.a.y
        val length = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val difference = (length - joint.length) / length * joint.stiffness
        val totalWeight = joint.a.weight + joint.b.weight
        val moveA = joint.a.weight / totalWeight
        val moveB = joint.b.weight / totalWeight
        joint.a.x += dx * difference * moveA
        joint.a.y += dy * difference * moveA
        joint.b.x -= dx * difference * moveB
        joint.b.y -= dy * difference * moveB
    }

    private fun collideGroups() {
        val ragdollPoints = ragdolls.flatMap { it.points }
        val propPoints = balls + crates.flatMap { it.points }
        for (bodyPoint in ragdollPoints) {
            for (propPoint in propPoints) separate(bodyPoint, propPoint)
        }
        for (i in balls.indices) {
            for (j in i + 1 until balls.size) separate(balls[i], balls[j])
        }
    }

    private fun separate(a: PhysicsParticle, b: PhysicsParticle) {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val minimum = (a.radius + b.radius) * 0.82f
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared < 0.0001f || lengthSquared >= minimum * minimum) return
        val length = sqrt(lengthSquared)
        val overlap = (minimum - length) / length
        val totalWeight = a.weight + b.weight
        val moveA = a.weight / totalWeight
        val moveB = b.weight / totalWeight
        a.x -= dx * overlap * moveA
        a.y -= dy * overlap * moveA
        b.x += dx * overlap * moveB
        b.y += dy * overlap * moveB
    }

    private fun resolveFloorAndPlatforms() {
        for (particle in particles) {
            if (particle.y + particle.radius > groundY) {
                val impact = particle.y - particle.oldY
                particle.y = groundY - particle.radius
                particle.oldY = particle.y + max(0f, impact) * 0.22f
            }
            for (platform in platforms) {
                if (particle.x in platform.left..platform.right &&
                    particle.y + particle.radius > platform.y &&
                    particle.y - particle.radius < platform.y + 16f
                ) {
                    val impact = particle.y - particle.oldY
                    particle.y = platform.y - particle.radius
                    particle.oldY = particle.y + max(0f, impact) * 0.18f
                }
            }
        }
    }

    private fun distance(a: PhysicsParticle, b: PhysicsParticle): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return sqrt(dx * dx + dy * dy)
    }
}
