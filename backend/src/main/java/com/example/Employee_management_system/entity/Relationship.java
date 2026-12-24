package com.example.Employee_management_system.entity;

/** Quan hệ của người phụ thuộc với nhân viên */
public enum Relationship {
    /** Con */
    CHILD,
    /** Vợ hoặc chồng */
    SPOUSE,
    /** Cha hoặc mẹ */
    PARENT,
    /** Người thân khác mà nhân viên đang nuôi dưỡng */
    OTHER
}
