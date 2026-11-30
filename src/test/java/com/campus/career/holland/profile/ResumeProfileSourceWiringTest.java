package com.campus.career.holland.profile;

import static org.assertj.core.api.Assertions.assertThat;

import com.campus.career.resume.ConfirmedResume;
import com.campus.career.resume.ConfirmedResumeRepository;
import com.campus.career.resume.ParsedResume;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 装配回归：default profile 下画像必须读 M1 的已确认档案，而不是 T5 的内存占位。
 *
 * <p>这个缺口是卢果在 D4 联调时发现的：{@link ArchiveResumeProfileSource} 此前故意没标
 * {@code @Component}（两个实现同时进容器会让构造器注入歧义），容器里于是只剩
 * {@link InMemoryResumeProfileSource}。结果确认入库写的是 {@link ConfirmedResumeRepository}，
 * 画像只读内存源，永远拿到空技能 —— 画像照常降级、推荐照常返回
 * {@code PROFILE_SKILL_MISSING}，而 M1 那条链路看起来是通的。
 *
 * <p>现在的分工是 profile 隔离：适配器在 {@code !test} 下装配，内存实现在 {@code test} 下装配。
 * 本类**故意不激活 test profile**，就是要断言生产装配，所以它在修复前必然失败 —— 这条用例
 * 存在的意义就是防止有人再把 {@code @Component} 从适配器上摘掉。
 */
@SpringBootTest
class ResumeProfileSourceWiringTest {

    @Autowired
    ResumeProfileSource source;

    @Autowired
    ConfirmedResumeRepository archive;

    @Test
    @DisplayName("M2 接线：default profile 下读档案适配器，且能读到确认入库的技能")
    void readsConfirmedArchiveNotInMemoryPlaceholder() {
        String student = "stu_wiring_01";
        archive.replace(student, ConfirmedResume.of(
                new ParsedResume(List.of(), List.of("Java", "SQL"), List.of(), List.of())));

        assertThat(source)
                .as("default profile 下注入的必须是档案适配器，不是内存占位")
                .isInstanceOf(ArchiveResumeProfileSource.class);

        Optional<ResumeSnapshot> snapshot = source.findConfirmed(student);
        assertThat(snapshot).as("确认入库后画像应能读到档案").isPresent();
        assertThat(snapshot.orElseThrow().skills()).contains("Java", "SQL");
    }

    @Test
    @DisplayName("M2 接线：没确认过档案的学生仍然是空，AC-5 的降级路径不被接线改掉")
    void unknownStudentStaysEmpty() {
        assertThat(source.findConfirmed("stu_wiring_never_confirmed")).isEmpty();
    }
}
