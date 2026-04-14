package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.vo.QuestionAdminVO;
import com.tianji.learning.service.IInteractionQuestionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import com.tianji.learning.domain.query.QuestionAdminPageQuery;

/**
 * <p>
 * 互动提问的问题表 前端控制器
 * </p>
 *
 * @author j1f
 * @since 2026-04-12
 */
@RestController
@RequestMapping("/admin/questions")
@Api(tags = "管理端互动提问的问题接口")
@RequiredArgsConstructor
public class InteractionAdminQuestionController {
    private final IInteractionQuestionService interactionQuestionService;
    @GetMapping("/page")
    @ApiOperation(value = "分页查询问题")
    public PageDTO<QuestionAdminVO> pageQuestionAdmin(QuestionAdminPageQuery pageQuery) {
        return interactionQuestionService.pageQuestionAdmin(pageQuery);
    }
    @GetMapping("/{id}")
    @ApiOperation(value = "根据id查询问题")
    public QuestionAdminVO getQuestionAdmin(@PathVariable Long id) {
        return interactionQuestionService.getQuestionAdmin(id);
    }
}
