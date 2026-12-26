package io.github.kiwiwhale.kiwi

@Target(AnnotationTarget.CLASS)
annotation class KiwiApplication

@Target(AnnotationTarget.CLASS)
annotation class Component

@Target(AnnotationTarget.CLASS)
annotation class Primary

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
