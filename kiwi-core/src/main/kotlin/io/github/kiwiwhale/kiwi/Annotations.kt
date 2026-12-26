package io.github.kiwiwhale.kiwi

@Target(AnnotationTarget.CLASS)
annotation class KiwiApplication

@Target(AnnotationTarget.CLASS)
annotation class Component

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class Primary

/** A function on a component whose result becomes injectable. Its parameters are injected. */
@Target(AnnotationTarget.FUNCTION)
annotation class Bean

/** Loads a component or bean only under one of these profiles. `"!prod"` means every other one. */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class Profile(vararg val value: String)

/** Binds `prefix.*` configuration keys to the primary constructor. */
@Target(AnnotationTarget.CLASS)
annotation class Config(val prefix: String)

/** Marks a function annotation that a plugin turns into a handler. */
@Target(AnnotationTarget.ANNOTATION_CLASS)
annotation class HandlerAnnotation

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class OnStart

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class OnStop

/** Receives what is passed to [EventPublisher.publish], matched by the parameter's type. */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class EventListener
